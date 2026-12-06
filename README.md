# Study Nook

## Team Information

### Team Members
- Theint Thin Zar Thu
- Onyx Chavanond
- Melody Luo
- Rolly Gao

---

## Project Description

### Domain
Productivity

Inspired by the "study until I finish this drink" concept, this application allows user to select a drink and set a timer. The drink will gradually decrease until the timer ends. The background of the timer will change according to the weather so that user can keep track of the weather outside when they are indoors. This application aims to increase productivity of users.

---

## User Stories

### User Story 1
As a user, I want to be able to set a timer and select a drink. The drink will decrease as the timer starts. This will provide a visualization of my progress which will help increase my productivity.

### User Story 2
As a user, I want to set a study-time goal and monitor my progress so I can accomplish my study goals.

### User Story 3
As a user, I want to be able to view my past study statistics so I can keep track of my productivity.

### User Story 4
As a user, I want the background to change according to the weather of my chosen city, so I have a personalized study environment.

### User Story 5
As a user, I want to be able to create and login to my account so that I can keep track of my study history and study goals.

### User Story 6
As a user, I want to view my schedule stored in external calendar so I can plan my study sessions.

### User Story 7
As a user, I want to be able to add other users as friends so that I can motivate myself to study.

### User Story 8
As a user, I want to be able to view what music my friends are listening to so that I can connect with my friends while studying.

---

## Use Cases

### Use Case 1
Name: Study Timer

Primary actor: User starting study session

Preconditions: 
- Timer hasn't started

Trigger: 
- The student sets timer, selects drinks and starts timer

Success outcome: Study session finishes and is recorded into study history

Main success scenario:
1. The user selects a drink and timer mode
2. The user starts a focus session
3. The user can pause and resume the session
4. The session ends manually, through countdown completion or through the pause timeout
5. The system records the active study time, excluding paused time
6. The system saves the session and updates Study History, goal progress, streaks and achievements accordingly

Extensions: 
- No active study time is recorded: the session is not saved
- Saving fails: the user can retry without creating a duplicate session
### Use Case 2
Name: Study goal

Primary actor: User setting/viewing goals

Preconditions:
- Application running

Trigger: 
- User opens study goal section

Success outcome: Progress of daily, weekly goal completion, streaks and permanent achievements is displayed

Main success scenario:

1. The user selects a daily or weekly goal
2. The user enters their target study time in minutes and saves the goal
3. The user completes Focus Sessions
4. The system automatically updates their goal progress based on their accumulated active study time
5. The system displays the completed minutes, target minutes, progress percentage and remaining minutes of goal
6. The system displays the user's current streak, longest streak and achievements

Extensions:
* Edit goal: goal is modified
* Delete goal: existing goal is deleted 
* Invalid target values: system notifies user of invalid input 
* Target reached: system displays that the goal has been met 
* Missing a daily goal: breaks the current streak (previously unlocked achievements remain unlocked)


### Use Case 3
Name: Study history and statistics

Primary actor: User viewing the study history

Preconditions: 
- Application running

Trigger: 
- User opens the Study History screen.

Success outcome: User can review saved study sessions and their study patterns.

Main success scenario:
1. User opens the Study History screen.
2. System retrieves successfully saved study sessions with positive active time.
3. System displays session dates, durations, and completion statuses.
4. User selects a date range.
5. System filters the session records.
6. System calculates and shows statistics such as total focus time and completed session count.
7. System displays the results in a chart.

Extensions:
- No saved sessions: System displays an empty message.
- No matching dates: System indicates that no records match the selected filter.
- Data loading failure: System displays an error message.

### Use Case 4
Name: Weather-based Study Environment

Primary actor: User

Preconditions: 
- User is on focus session screen

Trigger: 
- User enters or selects a city

Success outcome: System displays current weather-related background.

Main success scenario:
1. User inputs a city. 
2. System finds geographic coordinates of the city.
3. System sends a request to an external weather API.
4. System receives and interprets the weather information.
5. System categorizes the weather into "sunny", "cloudy", "rainy", "snowy" and "thunder".
6. Application updates the background of focus session to match the weather conditions.

Extensions:
- Invalid city: System asks the user to enter another location.
- API unavailable: System keeps a default background and displays an error message.
- Unexpected weather: System uses a default background.
- Slow API response: The timer remains responsive while weather data is loading.

### Use Case 5
Name: Sign Up

Primary actor: New user

Preconditions:
- User does not have an account
- User is on the sign-up screen

Trigger:
- The user enters their account details and submits the sign-up form

Success outcome: A new account is created and the user is logged in with an empty study history and no study goals

Main success scenario:
1. User opens the sign-up screen
2. User enters a username and password
3. User confirms their password
4. User clicks sign up
5. System validates the details and confirms no account already exists with them
6. System creates the account
7. User is logged in and taken to the home screen

Extensions:
- Missing fields: System highlights the empty fields and prompts the user to fill them in
- Invalid email or username: System displays an error and asks the user to enter a valid one
- Weak password: System explains the password requirements and prompts the user to choose a new password
- Passwords do not match: System displays an error and prompts the user to re-enter the confirmation
- Account already exists: System informs the user and offers to take them to the login screen
- Connection failure: System displays an error and the user can retry sign-up

### Use Case 6
Name: Login

Primary actor: Registered user

Preconditions:
- User has an existing account
- User is not currently logged in

Trigger:
- The user enters their credentials and clicks log in

Success outcome: User is authenticated and can access their saved study history and study goals

Main success scenario:
1. User opens the login screen
2. User enters their username and password
3. User clicks log in
4. System verifies the credentials
5. System loads the user's study history and study goals
6. User is taken to the home screen

Extensions:
- Missing fields: System prompts the user to fill in both fields
- Incorrect credentials: System displays an error and prompts the user to try again
- Account not found: System informs the user and offers to take them to the sign-up screen
- Connection failure: System displays an error and the user can retry
- Log out: User ends their session and is returned to the login screen

### Use Case 7
Name: View External Calendar Schedule

Primary actor: Logged-in user

Preconditions:
- User is logged in
- User has an account with an external calendar service
  Trigger:
- The user opens the schedule view
  Success outcome: User sees their external calendar events and can use them to decide when to schedule study sessions

Main success scenario:
1. User navigates to the schedule view
2. User clicks connect calendar
3. System redirects the user to the external calendar service to sign in and grant read access
4. User approves access
5. System retrieves the user's calendar events
6. System displays the events in the schedule view
7. User reviews their free and busy times to plan a study session

Extensions:
- Already connected: System skips the authorization steps and loads the events directly
- Access denied: User declines permission, so the system displays a message explaining that the schedule cannot be shown without access
- No events: System displays an empty schedule and indicates the user is free
- Change date range: User switches between upcoming and date range views and the system reloads the events
- Refresh: User manually refreshes the schedule to retrieve the latest events
- Expired authorization: System prompts the user to reconnect their calendar account
- Connection failure: System displays an error and shows the last retrieved schedule if available
- Disconnect: User removes the calendar connection but stored events remain

### Use Case 8
Name: Add Friend

Primary actor: Logged-in user sending a friend request

Preconditions:
- User is logged in
- The user they want to add has an account

Trigger:
- The user searches for another user and clicks add friend

Success outcome: The other user accepts the request and both users appear in each other's friends list

Main success scenario:
1. User opens the friends screen
2. User searches for another user by username
3. System displays the matching user
4. User clicks send friend request
5. System sends a friend request to the other user
6. The other user receives the request and accepts it
7. System adds each user to the other's friends list
8. User sees the new friend in their friends list

Extensions:
- No match: System informs the user that no account was found and prompts them to search again
- Adding self: System displays an error and prevents the request
- Already friends: System informs the user and does not send another request
- Request already pending: System informs the user that a request has already been sent
- Request declined: The other user declines and no friendship is created
- Remove friend: User removes an existing friend and both users are removed from each other's friends lists
- Connection failure: System displays an error and the request is not sent

### Use Case 9
Name: Share Spotify playback with accepted friends

Primary actor: Logged-in user with a Spotify account

Preconditions:
- Study Nook is running with a Spotify Client ID configured
- At least one accepted friend is signed in to view shared playback

Trigger:
- The user opens **Focus Session → Stats → Connect Spotify**

Success outcome: Accepted friends can see the shared song and artist in their Focus Session sidebar

Main success scenario:
1. The user signs in to Spotify in their browser and grants Study Nook access.
2. While a song is playing, the current artist appears beneath the drink illustration.
3. The Stats sidebar displays the user's top three artists over approximately the past four weeks.
4. The user starts a Focus Session and selects **Share my current song**.
5. Accepted friends open **Focus Session → Stats** and see the shared track under **Friends sharing playback**. They can view it without connecting Spotify.

Extensions:
- When Spotify playback is paused or stopped, the current artist label disappears and sharing clears on the next playback refresh.
- Playback refreshes every 30 seconds while the Focus Session screen is open. The user can also select **Refresh Spotify** to update their playback immediately.
- Turning sharing off, pausing or ending the Focus Session, leaving the screen, or signing out clears the device's shared track when connected. Pausing retains the opt-in so sharing can resume with the timer.
- Friend activity refreshes automatically while the Focus Session screen is open. Only current accepted friendships are eligible, and an unrefreshed track expires after 90 seconds.

---

## Minimal Viable Product (MVP)

| Team Member | MVP Use Case |
|-------------|--------------|
| Theint Thin Zar Thu | Study Goals |
| Onyx | Weather-based Environment |
| Melody Luo | Study Timer |
| Rolly Gao | Study Analytics |

## Other Use Cases
| Team Member         | Use Case                                                                |
|---------------------|-------------------------------------------------------------------------|
| Theint Thin Zar Thu | Friend Request + Calendar(UI & Use Case) + Spotify Supabase integration |
| Onyx                | Calendar(OAuth & API)                                                   |
| Melody Luo          | Friend Music Viewing                                                    |
| Rolly Gao           | Authentication                                                          |

---

## Entities

#### Entity 1: CalendarEvent
Stores required data relating to an event in calendar.

Attributes:
* boolean allDay
* boolean editable
* boolean deletable
* String eventId
* String calendarId
* String title
* String description
* ZonedDateTime startTime
* ZonedDateTime endTime
#### Entity 2: DailyStudyGoalResult
Stores data about progress of a daily goal on a specific date.

Attributes:
* LocalDate date
* int targetMinutes
* int completedMinutes
#### Entity 3: FriendRequest
Stores data about a friend request that the user makes.

Attributes:
* UUID requestId
* String sender
* String receiver
* Status status
#### Entity 4: StudyGoal
Stores data relating to a study goal that user makes.

Attributes:
* GoalType goalType
* targetMinutes
#### Entity 5: StudyGoalProgress
Stores data relating to the progress user is making towards a study goal.

Attributes:
* StudyGoal goal
* int completedMinutes
#### Entity 6: StudyStreak
Stores data relating to user's current and longest study streak.

Attributes:
* currentStreak
* int longestStreak
#### Entity 7: User
Stores data relating to each user's account.

Attributes:
* String username
* String password
#### Entity 9: Weather
Stores required data about a specific weather.

Attributes:
* int Code
* String Condition
* int is_day
* String image


---

## API Usage

### API Name: Weather API

**Documentation:** https://www.weatherapi.com/docs/

Example call: Current Weather London

{ "location": { "name": "London", "region": "City of London, Greater London", "country": "United Kingdom", "lat": 51.5171, 
"lon": -0.1062, "tz_id": "Europe/London", "localtime_epoch": 1794846341, "localtime": "2026-11-16 16:25" }, 
"current": { "last_updated_epoch": 1794845700, "last_updated": "2026-11-16 16:15", "temp_c": 6, "temp_f": 42.8, "is_day": 0, 
"condition": { "text": "Partly Cloudy", "icon": "//cdn.weatherapi.com/weather/64x64/night/116.png", "code": 1003 }, 
"wind_mph": 2.2, "wind_degree": 279, "pressure_mb": 1005, "precip_mm": 0, "humidity": 70, "cloud": 26, "feelslike_c": 3.6, 
"windchill_c": 6, "heatindex_c": 6, "vis_miles": 6, "uv": 0, "gust_mph": 6.4, "will_it_rain": 0, "chance_of_rain": 8, 
"will_it_snow": 0, "chance_of_snow": 0 } }

**How it is used in the program:** We used Weather api to get the current weather in the city that the user selects and
updates the background of the timer accordingly.


### API Name: Google Calendar API

**Documentation:** https://developers.google.com/workspace/calendar/api/guides/overview

**How it is used in the program:** We used Google Calendar API to access user's Google Calendar
with authorization to get and write events into user's existing schedule.

### API Name: Supabase API

**Documentation:** https://supabase.com/docs

**How it is used in the program:** We used Supabase to store all data including user account, study goals, study history
and friend request.

### API Name: Spotify API

**Documentation:** https://developer.spotify.com/documentation/web-api

**How it is used in the program:** Study Nook shows the current artist beneath the drink and the user's top three recent artists in the Stats sidebar. The desktop app uses Spotify authorization with PKCE. Supabase receives only the optional shared song and artist text for that device. Spotify credentials and tokens are not sent to Supabase.

---

## Design Diagrams
### UI Design

We created our UI mock-up on Figma: https://www.figma.com/design/YSTlU7VrgzNDMusT0dzmcn/Study-Nook?node-id=1-2&t=zdmx0CAQMoOZQGze-1
### UML Class Diagram
#### Focus Session UML Diagram
![Focus Session class diagram](./focus-session.svg)

[View editable PlantUML source](./focus-session.puml)

#### Weather Use Case
![UML of Weathe Use Case](plantuml/weatheruml.png)

#### Study Goal Use Cases

##### Set/Edit Study Goal
![Set/Edit Study Goal UML](plantuml/01-set-edit-goal.png)

##### Delete Study Goal
![Delete Study Goal UML](plantuml/02-delete-goal.png)

##### Study Goal Progress
![Study Goal Progress UML](plantuml/03-goal-progress.png)

##### Study Streaks and Achievements
![Study Streaks and Achievements UML](plantuml/04-streaks-achievements.png)

##### View Study History
![View-Study-History-UML.png](plantuml/View-Study-History-UML.png)

### Sequence Diagrams
### User signup - success
![Signup-Sequence-Simplified.png](plantuml/Signup-Sequence-Simplified.png)

### User login - success 
![Login-Sequence-Simplified.png](plantuml/Login-Sequence-Simplified.png)

### View Study History
![View-Study-History-Sequence-Clean.png](plantuml/View-Study-History-Sequence-Clean.png)

---

## How to Run
### Prerequisites
- Java 11 (JDK 11)
- Apache Maven 3.9+

### Config

#### Enable Spotify in IntelliJ

1. Open the Study Nook app in the Spotify Developer Dashboard. The app uses the **Web API**.
2. In the app settings, register `http://127.0.0.1:8765/spotify-callback` as a redirect URI and save it. Copy the app’s **Client ID**. Confirm that the Spotify accounts used for testing are allowed by the app configuration.

Configure API key and path to credentials file into environmental variables of [app.Launcher](src/main/java/app/Launcher.java)
file with these variable names:

`key="..." ; STUDYNOOK_GOOGLE_CREDENTIALS = "path to file"; SPOTIFY_CLIENT_ID="..."`

### Run
Run the application through its launcher class, `app.Launcher`:

---

## Notes
