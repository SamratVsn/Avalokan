# Avalokan

A native Android app for discovering Nepal's heritage — historical places, cultural stories, and local events in one place.

Avalokan brings together the places worth visiting, the stories behind them, and the festivals happening around you. It is built with Kotlin and Jetpack Compose, uses Firebase for content and accounts, and keeps a local cache so the app stays useful when the network does not.

## Screenshots

| Home | Discover |
| :---: | :---: |
| <img src="docs/screenshots/home.png" width="300" alt="Home screen with Story of the Day and Historical Gems" /> | <img src="docs/screenshots/discover.png" width="300" alt="Discover screen with search, category filters, and place cards" /> |
| **Story of the Day**, historical places, and event discovery | Search, category filters, place cards, and save toggles |

| Place details | Events |
| :---: | :---: |
| <img src="docs/screenshots/place-detail.png" width="300" alt="Place detail screen with sourced practical details and saved state" /> | <img src="docs/screenshots/events.png" width="300" alt="Events screen with a featured festival and upcoming events" /> |
| Facts, description, directions, sharing, and saving | Featured festival and upcoming events with organizer links |

## About

Nepal has centuries of history spread across its cities, temples, and living traditions. The information is out there, but it is usually scattered across travel sites, social posts, and local knowledge.

Avalokan puts that experience in one place: browse heritage sites, read editorial stories, find events, and keep a personal collection of the places you want to visit. An account is optional — the app works without signing in, and an anonymous session is created automatically so content can load.

## Features

- **Explore heritage places** — browse historical, cultural, and spiritual sites with descriptions and practical details shown only when they have a recorded source.
- **Nearby Heritage** — see heritage places around you sorted nearest first, with category and radius filters. Distances use the Haversine great-circle formula and are calculated on-device from cached place coordinates; your location is never uploaded or saved. Location access is foreground-only and requested after an in-app explanation, with separate handling for denial, permanent denial, disabled location services, unavailable fixes, and retry.
- **Search and filter** — find places by name and narrow the list by category.
- **Read stories** — a featured Story of the Day and full editorial story screens.
- **Find events** — a featured festival, an upcoming events list, and a Book Now action that opens the organizer's link when one is available.
- **Save for later** — bookmark places, favorite events, mark visited places, and like or save stories. Collections are stored locally first and sync to your account's Firestore document when you sign in.
- **Optional account** — continue anonymously, or sign in with email/password or Google to sync your display name, bio, and collections across devices. Guest collections are merged into the account on first sign-in.
- **Account security** — forgot-password reset emails, in-app password change with re-authentication, and email verification links from the Security screen.
- **In-app updates** — the Home bell opens an Updates feed built from cached stories and events.
- **Profile** — display name, bio, a photo picked from your device, saved places, visited places, favorite events, and saved stories.
- **Settings** — light, dark, or system theme; account security; clear cached content; reset local data; sign out.
- **Offline-friendly** — Firestore content is cached in Room and the last good copy stays on screen when a network request fails. Saved collections remain editable offline and reconcile on reconnect.
- **Clear screen states** — loading, empty, and error views with retry actions on the main list screens.

## Technology

| Area | Tools |
| --- | --- |
| Language | Kotlin, coroutines and Flow |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | MVVM, repository interfaces, Hilt dependency injection |
| Local storage | Room, DataStore |
| Backend | Firebase Authentication, Cloud Firestore, Firebase Analytics |
| Location | Google Play Services Fused Location Provider, on-device Haversine distance |
| Sign-in | Credential Manager and Google Identity |
| Images | Coil |
| Testing | JUnit, Turbine, coroutines-test, AndroidX Test, Compose UI Test |

Avalokan supports Android 7.0 (API 24) and above.

## Architecture

The app is split into three layers: `ui/` for Compose screens and ViewModels, `domain/` for the models and repository interfaces the UI depends on, and `data/` for Firebase and Room implementations. ViewModels never see Room entities or Firestore documents.

Content is read from Cloud Firestore and cached in Room. The UI observes Room, so screens stay responsive and readable offline; Firestore updates are written into the cache in the background. Hilt wires the layers together, and local preferences such as theme and saved IDs live in DataStore.

### Account collections and sync

Saved places, favorite events, visited places, liked stories, and saved stories are persisted in DataStore as the source of truth for the UI and mirrored to fields on `users/{uid}` in Firestore (`savedPlaceIds`, `favoriteEventIds`, `visitedPlaceIds`, `likedStoryIds`, `savedStoryIds`, `collectionsUpdatedAt`). `UserLibrarySync` reconciles the two with last-writer-wins timestamps: guest libraries stay strictly local, a guest library is unioned into an account on first sign-in, and signing out clears account-owned local collections so they cannot leak to another account on a shared device. Firestore security rules in `firestore.rules` make `places`, `events`, and `stories` public read-only content and restrict `users/{uid}` to its owner.

### Nearby Heritage and location privacy

Nearby distances are computed entirely on the device. `GetNearbyHeritageUseCase` validates coordinates, measures each place with the Haversine formula, and sorts nearest first; `NearbyHeritageViewModel` combines one fresh location fix with Room's cached place list. No external places API is used, no coordinates are sent to Firebase, and the fix itself is never persisted.

The manifest declares only `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION` (no background location). The app explains why it needs location before showing the system prompt, accepts either approximate or precise permission, makes one-shot requests with a timeout, and offers distinct recovery paths: retry after a denial, open app settings after permanent denial, open device location settings when services are off, or browse all places without location. Because place coordinates are stored in Room, nearby results still work offline after the place catalogue has synced.

## Getting started

### Requirements

- A recent version of Android Studio with its bundled JDK
- An Android device or emulator running Android 7.0 (API 24) or higher
- A Firebase project for authentication and content

### Set up Firebase

1. Create a Firebase project and add an Android app with the package name `com.example.avalokan`.
2. Enable **Anonymous**, **Email/Password**, and **Google** sign-in.
3. Create a Cloud Firestore database with `places`, `events`, and `stories` collections. Profile data and synced collections use a `users` collection.
4. Deploy the included security rules, for example with the Firebase CLI (`firebase deploy --only firestore:rules` using the checked-in `firebase.json` and `firestore.rules`), or paste `firestore.rules` into the Firestore Rules tab in the console.
5. Download `google-services.json` and place it in `app/`.
6. Copy `secrets.properties.example` to `secrets.properties` and set `GOOGLE_SERVER_CLIENT_ID` to your Firebase web client ID. Both files are kept out of version control.

Password reset and email verification use Firebase Authentication's built-in email templates; configure the sender name and template details in the Firebase console if needed.

### Run the app

Open the project in Android Studio and run it on a device or emulator. From the command line:

```bash
git clone https://github.com/SamratVsn/Avalokan.git
cd Avalokan
./gradlew :app:assembleDebug
```

### Run the tests

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest   # requires a connected device or emulator
```

## Project status

Avalokan is a **working beta**. Browsing, search, stories, events, saving, profiles, and authentication work end to end. It is not production-ready and is not published on Google Play.

Some parts are intentionally simple for now: the Book Now action opens the organizer's link when one is available rather than processing a booking in the app, the updates feed is generated in-app from cached stories and events rather than push notifications (FCM), the place gallery remains a placeholder, and avatars stay on the device. Synced collections use last-writer-wins reconciliation by timestamp rather than real-time merge per item, so concurrent offline edits on two devices are not combined field-by-field. Nearby Heritage lists only places that have valid latitude/longitude in the synced catalogue; places without coordinates are omitted rather than guessed, and distance is straight-line great-circle distance rather than travel distance.

## Contributing

Contributions and suggestions are welcome, especially around accessibility,
Android architecture, and heritage content. Fork the repository, create a
branch, make your changes, run the tests, and open a pull request describing
what changed.

Unless you explicitly state otherwise, contributions you submit are accepted
under the same AGPL-3.0-or-later terms that cover this project.

## Credits

Screenshots were captured from the running app.

Avalokan bundles the Inter and Montserrat typefaces under the SIL Open Font
License 1.1 and uses Material icons under Apache-2.0. See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for the full inventory.

## Author

**Samrat Parajuli**

[Portfolio](https://samratparajuli0.com.np) · [GitHub](https://github.com/SamratVsn) · [LinkedIn](https://www.linkedin.com/in/samratvsn/)

## Licence

Avalokan is free software licensed under the **GNU Affero General Public
License, version 3 or later (AGPL-3.0-or-later)**. The complete, unmodified
licence text is in [LICENSE](LICENSE).

You may use, study, modify, and redistribute the code under those terms. If you
run a modified version as a network service, section 13 of the AGPL requires you
to offer that service's users the Corresponding Source.

Original Avalokan source is © 2026 Samrat Parajuli. Third-party libraries,
fonts, and icons remain under their own licences; see
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The Avalokan name, logo, and
official branding are **not** granted by the software licence; see
[TRADEMARKS.md](TRADEMARKS.md).

**Not covered by the AGPL:** Firebase, Google Play services, Google Identity,
and related Google SDKs are proprietary components governed by Google's terms.
They are not open source, and combining them with this AGPL application raises
an unresolved compliance question. Read
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) before redistributing builds.
