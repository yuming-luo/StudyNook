package view;

import entity.CalendarEvent;
import interface_adapter.google_calendar.CalendarController;
import interface_adapter.google_calendar.CalendarViewModel;
import use_case.google_calendar.CalendarInputData;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.BooleanSupplier;

import use_case.google_calendar.CalendarOutputData.Result;
import static use_case.google_calendar.CalendarOutputData.Result.LOADED;

/** Calendar panel hosted by StudyNook's JavaFX shell. Storage calls run off the Swing thread. */
public final class CalendarView extends JPanel implements Scrollable {
    private static final int COMPACT_WIDTH = 410;
    private static final int PREFERRED_HEIGHT = 355;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm");

    private final CalendarController controller;
    private final CalendarViewModel model;
    private final ZoneId zone;
    private final JList<CalendarEvent> events = new JList<>();
    private final JTextArea details = new JTextArea(3, 24);
    private final JTextField from = new JTextField(9);
    private final JTextField through = new JTextField(9);
    private final JLabel mode = new JLabel();
    private final JLabel message = new JLabel(" ");
    private final JButton upcoming = new JButton("Upcoming");
    private final JButton filter = new JButton("Show range");
    private final JButton refresh = new JButton("Refresh");
    private final JButton create = new JButton("New event");
    private final JButton edit = new JButton("Edit");
    private final JButton delete = new JButton("Delete");
    private Runnable activeFilter;
    private boolean busy;
    private final BooleanSupplier sessionActive;
    private final boolean live;
    private final JLabel connectionStatus = new JLabel();
    private final JButton connect = new JButton("Connect Google Calendar");
    private final JButton disconnect = new JButton("Disconnect Google Calendar");

    public CalendarView(CalendarController controller, CalendarViewModel model, ZoneId zone) {
        this(controller, model, zone, null);
    }

    public CalendarView(CalendarController controller, CalendarViewModel model, ZoneId zone,
                        BooleanSupplier sessionActive) {
        super(new BorderLayout(8, 8));
        this.live = sessionActive != null;
        this.sessionActive = live ? sessionActive : () -> true;
        this.controller = controller;
        this.model = model;
        this.zone = zone;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        LocalDate today = LocalDate.now(zone);
        from.setText(today.toString());
        LocalDate last = today.plusWeeks(1);
        through.setText(last.toString());
        setActiveFilter(() -> controller.viewRange(today, last), rangeLabel(today, last));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(controlRow(connectionStatus));
        if (live) {
            header.add(controlRow(connect, disconnect));
        }
        JLabel fromLabel = new JLabel("From");
        fromLabel.setLabelFor(from);
        JLabel throughLabel = new JLabel("Through");
        throughLabel.setLabelFor(through);
        header.add(controlRow(fromLabel, from, throughLabel, through));
        header.add(controlRow(upcoming, filter, refresh));
        header.add(controlRow(mode));
        add(header, BorderLayout.NORTH);

        events.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        events.getAccessibleContext().setAccessibleName("Calendar events");
        events.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                           boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                CalendarEvent event = (CalendarEvent) value;
                String when = event.isAllDay() ? allDayLabel(event)
                        : local(event.getStartTime()).format(DATE_TIME) + " – " + local(event.getEndTime()).format(DATE_TIME);
                label.setText(when + "   " + event.getTitle());
                return label;
            }
        });
        events.addListSelectionListener(event -> updateSelection());
        add(new JScrollPane(events), BorderLayout.CENTER);

        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.getAccessibleContext().setAccessibleName("Event description");
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(new JScrollPane(details), BorderLayout.CENTER);
        JPanel actions = controlRow(create, edit, delete);
        JPanel controls = new JPanel(new BorderLayout());
        controls.add(actions, BorderLayout.NORTH);
        controls.add(message, BorderLayout.SOUTH);
        footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        upcoming.addActionListener(event -> load(controller::viewUpcoming, "Viewing: Upcoming"));
        filter.addActionListener(event -> selectRange());
        refresh.addActionListener(event -> load(activeFilter, mode.getText()));
        create.addActionListener(event -> openForm(null));
        edit.addActionListener(event -> openForm(events.getSelectedValue()));
        delete.addActionListener(event -> confirmDelete());
        connect.addActionListener(event -> changeConnection(controller::connect, true));
        disconnect.addActionListener(event -> changeConnection(controller::disconnect, false));
        if (live) {
            changeConnection(controller::checkConnection, true);
        }
        else {
            load(activeFilter, mode.getText());
        }
    }

    private static JPanel controlRow(Component... controls) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 2));
        for (Component control : controls) {
            row.add(control);
        }
        return row;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(COMPACT_WIDTH, Math.max(PREFERRED_HEIGHT, getMinimumSize().height));
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() != null && getParent().getWidth() >= COMPACT_WIDTH;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(16, (orientation == SwingConstants.VERTICAL ? visible.height : visible.width) - 16);
    }

    private void changeConnection(Runnable operation, boolean loadIfConnected) {
        final String[] feedback = new String[1];
        runInBackground(() -> {
            operation.run();
            feedback[0] = model.getMessage();
            if (loadIfConnected && model.isConnected() && sessionActive.getAsBoolean()) {
                activeFilter.run();
                if (!model.getMessage().isEmpty()) {
                    feedback[0] = model.getMessage();
                }
            }
        }, () -> render(feedback[0]));
    }

    private void selectRange() {
        try {
            LocalDate first = LocalDate.parse(from.getText().strip());
            LocalDate last = LocalDate.parse(through.getText().strip());
            load(() -> controller.viewRange(first, last), rangeLabel(first, last));
        }
        catch (DateTimeParseException exception) {
            message.setText("Enter dates as YYYY-MM-DD.");
        }
    }

    private void setActiveFilter(Runnable operation, String label) {
        activeFilter = operation;
        mode.setText(label);
    }

    private static String rangeLabel(LocalDate first, LocalDate last) {
        return "Viewing: Date range (" + first + " through " + last + ")";
    }

    private void load(Runnable filterOperation, String label) {
        runInBackground(filterOperation, () -> {
            if (model.getResult() == LOADED) {
                setActiveFilter(filterOperation, label);
            }
            render(model.getMessage());
        });
    }

    private void openForm(CalendarEvent selected) {
        JTextField title = new JTextField(selected == null ? "" : selected.getTitle(), 18);
        JTextField date = new JTextField(selected == null ? LocalDate.now(zone).toString()
                : local(selected.getStartTime()).toLocalDate().toString());
        JTextField start = new JTextField(selected == null ? "09:00" : local(selected.getStartTime()).toLocalTime().toString());
        JTextField end = new JTextField(selected == null ? "10:00" : local(selected.getEndTime()).toLocalTime().toString());
        JTextArea description = new JTextArea(selected == null ? "" : selected.getDescription(), 3, 18);
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        addField(form, "Title", title);
        addField(form, "Date (YYYY-MM-DD)", date);
        addField(form, "Start (HH:MM)", start);
        addField(form, "End (HH:MM)", end);
        form.add(new JLabel("Description"));
        form.add(new JScrollPane(description));

        while (JOptionPane.showConfirmDialog(this, form, selected == null ? "New event" : "Edit event",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                CalendarInputData input = new CalendarInputData(title.getText().strip(), description.getText(),
                        LocalDate.parse(date.getText().strip()), LocalTime.parse(start.getText().strip()),
                        LocalTime.parse(end.getText().strip()));
                if (selected == null) {
                    mutate(() -> controller.create(input), input.getDate());
                }
                else {
                    mutate(() -> controller.update(selected, input), null);
                }
                return;
            }
            catch (DateTimeParseException exception) {
                JOptionPane.showMessageDialog(this, "Enter a valid date and times.");
            }
        }
    }

    private static void addField(JPanel form, String name, JTextField field) {
        JLabel label = new JLabel(name);
        label.setLabelFor(field);
        form.add(label);
        form.add(field);
    }

    private void confirmDelete() {
        CalendarEvent selected = events.getSelectedValue();
        if (selected != null && JOptionPane.showConfirmDialog(this, "Delete “" + selected.getTitle() + "”?",
                "Delete event", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            mutate(() -> controller.delete(selected), null);
        }
    }

    private void mutate(Runnable mutation, LocalDate createdDate) {
        Runnable nextFilter = createdDate == null ? activeFilter
                : () -> controller.viewRange(createdDate, createdDate);
        final String[] feedback = new String[1];
        runInBackground(() -> {
            mutation.run();
            feedback[0] = model.getMessage();
            if (model.getResult() != Result.ERROR && model.getResult() != Result.DISCONNECTED
                    && sessionActive.getAsBoolean()) {
                nextFilter.run();
                if (model.getResult() == Result.ERROR || model.getResult() == Result.DISCONNECTED) {
                    feedback[0] += " Refresh failed: " + model.getMessage();
                }
            }
        }, () -> {
            if (createdDate != null && model.getResult() == LOADED) {
                from.setText(createdDate.toString());
                through.setText(createdDate.toString());
                setActiveFilter(nextFilter, rangeLabel(createdDate, createdDate));
            }
            render(feedback[0]);
        });
    }

    private void runInBackground(Runnable operation, Runnable finished) {
        if (busy || !sessionActive.getAsBoolean()) {
            return;
        }
        setBusy(true);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                if (sessionActive.getAsBoolean()) {
                    operation.run();
                }
                return null;
            }

            @Override
            protected void done() {
                if (!sessionActive.getAsBoolean()) {
                    return;
                }
                try {
                    get();
                    finished.run();
                }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    message.setText("Calendar operation interrupted.");
                }
                catch (ExecutionException exception) {
                    message.setText("Calendar operation failed.");
                }
                finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void render(String feedback) {
        if (model.getResult() == LOADED || model.getResult() == Result.DISCONNECTED) {
            List<CalendarEvent> rows = model.getEvents();
            events.setListData(rows.toArray(new CalendarEvent[0]));
        }
        message.setText(feedback.isEmpty() ? " " : feedback);
        updateSelection();
    }

    private void setBusy(boolean value) {
        busy = value;
        boolean connected = !live || model.isConnected();
        for (JButton button : List.of(upcoming, filter, refresh, create)) {
            button.setEnabled(!busy && connected);
        }
        connect.setVisible(live && !connected);
        disconnect.setVisible(live && connected);
        connect.setEnabled(!busy && !connected);
        disconnect.setEnabled(!busy && connected);
        String status = live ? (connected ? "Google Calendar connected" : "Google Calendar disconnected")
                : "Local preview";
        connectionStatus.setText((busy ? "Working… • " : "") + status + " • " + zone);
        updateSelection();
    }

    private void updateSelection() {
        CalendarEvent selected = events.getSelectedValue();
        details.setText(selected == null ? "" : selected.getDescription());
        boolean saved = (!live || model.isConnected()) && selected != null && selected.getEventId() != null;
        edit.setEnabled(!busy && saved && selected.isEditable()
                && local(selected.getStartTime()).toLocalDate().equals(local(selected.getEndTime()).toLocalDate()));
        delete.setEnabled(!busy && saved && selected.isDeletable());
    }

    private static String allDayLabel(CalendarEvent event) {
        LocalDate first = event.getStartTime().toLocalDate();
        LocalDate last = event.getEndTime().toLocalDate().minusDays(1);
        return (last.isAfter(first) ? first + " – " + last : first.toString()) + " • All day";
    }

    private ZonedDateTime local(ZonedDateTime time) {
        return time.withZoneSameInstant(zone);
    }
}
