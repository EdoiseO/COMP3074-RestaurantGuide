# Restaurant Guide

COMP3074 Mobile Application Development I · Fall 2026 · Team P12.

Android app built with Kotlin and Jetpack Compose. Save restaurant details, search and filter your list, view photos, add visit notes and choose half-star ratings.

## Run the app

1. Clone this repository and open it in Android Studio.
2. Install Android SDK Platform 37 and use JDK 21.
3. Sync Gradle, then run `app` on a device or emulator (Android API 24 or newer).

```sh
git clone https://github.com/EdoiseO/COMP3074-RestaurantGuide.git
cd COMP3074-RestaurantGuide
./gradlew :app:assembleDebug :app:lintDebug
```

Unit tests: `./gradlew :app:testDebugUnitTest`. Device tests: `./gradlew :app:connectedDebugAndroidTest`. Stop the emulator when finished.

## Prototype status

Includes Splash, Restaurant List, Details, Add/Edit, photo gallery with zoom, visit notes, a map preview, tap-to-dial phone numbers, sharing and About. Back preserves list filters; form Save applies changes and Back discards them.

Restaurants are saved locally with Room. Screens observe a Room-backed `RestaurantStore` through a ViewModel, with loading/retry states and errors that keep unsaved drafts available. Save and Delete navigate only after the write succeeds. Bundled images and maps use stable resource names; tags, photo URIs and captions use JSON arrays. Fresh installs and resets of the unreleased version 1 database atomically seed four demo restaurants: Two Brothers Shawarma, Midyeci Riza, La Unica and The Fry. Adding a new starter record does not alter existing version 2 databases. Normal opens and future migrations must not re-seed deleted demos. Only newly added photos are checked before saving, with the form locked throughout. Existing unavailable photos do not block notes or caption edits. Persistable read grants are retained and released only when no saved cover/album uses them. Readable photos whose provider refuses permanent access still save with a session-only warning; unavailable sources leave the draft intact. The full map looks up saved addresses on devices with a configured Maps key and a working geocoder. Static previews and the directions link remain available when a live map cannot be displayed. Users can opt in to showing their approximate location on a live map. Share opens a text chooser with a copyable fallback; actual external handoffs still need device verification.

## Project links

- [Figma design](https://www.figma.com/design/8Z8T16iL2SBTzZm6pUShAA)
- [Functional prototype demo (November)](https://youtu.be/kSDA8oDyH7M)
- [Design presentation (October)](https://drive.google.com/file/d/1W0jKW0yuCQhGVjLw8sTrYKg9-VvY8BYh/view)
- [Project design proposal](https://docs.google.com/document/d/1NKr3KEbKyUrFnKXlOMboBQbfbuzSqtX0LajzcLMMMd0/edit)

Team: Kalid Ali, Phillip Onofua, Mohamed Amine OUATAR and Joshua Zaakir.

## Demo data and asset sources

Restaurant cover/storefront photos were supplied for the prototype. Gallery images are illustrative demo seeds, not evidence of personal visits. Ratings are sample personal ratings, not public review scores. The original three restaurant details were checked on October 10, 2026; The Fry (Bloor) was checked on November 8, 2026.

Two Brothers gallery photos come from its [official menu](https://twobrothersshawarma.ca/menu.html): [chicken shawarma](https://twobrothersshawarma.ca/images/py1_0531251x167.jpg?crc=18501946), [falafel](https://twobrothersshawarma.ca/images/py1_0536250x167.jpg?crc=3880655379), [baklava](https://twobrothersshawarma.ca/images/baklava250x167.jpg?crc=4293132223).

Static map captures retain Google attribution. Sources: [Two Brothers — Lake Shore](https://www.google.com/maps/place/Two+Brothers+Shawarma/@43.6172762,-79.4877795,17z/data=!3m1!4b1!4m6!3m5!1s0x882b3729700d7e15:0xa05a056e52c3859f!8m2!3d43.6172762!4d-79.4877795!16s%2Fg%2F11smnm5rc3), [Midyeci Riza](https://www.google.com/maps/place/Midyeci+Riza+by+Prince+of+Mussels/@43.7300443,-79.4710286,17z/data=!3m1!4b1!4m6!3m5!1s0x882b31867a95576f:0x1082bb3ec78b0500!8m2!3d43.7300443!4d-79.4710286!16s%2Fg%2F11vwzjhyt4), [La Unica — Wilson](https://www.google.com/maps/place/La+%C3%9Anica+Panader%C3%ADa/@43.730735,-79.4677359,17z/data=!3m1!4b1!4m6!3m5!1s0x882b330b69afd299:0x6a4a531911bca2ac!8m2!3d43.730735!4d-79.4677359!16s%2Fg%2F11vkdp66zw).

Other demo details: [Midyeci Riza contact](https://midyeciriza.com/contact/) and [menu](https://midyeciriza.com/menu/); [La Unica locations](https://launica.ca/), [Wilson menu](https://launica.ca/wp-content/uploads/2026/04/Menu-La-Unica-Wilson.pdf) and [Wilson ordering page](https://www.ubereats.com/store/la-unica-panaderia-%C2%B7-wilson/wyHgx-N6UwurWSBfJJpprg). Official Midyeci/La Unica website food photographs are not bundled.

The Fry uses its [official Bloor location](https://thefry.ca/locations/bloor) and [menu](https://thefry.ca/menu). The seed uses the official phone number, 647-352-0999, and a sample personal rating of 3.5/5. Its cover and chicken-plates reference photos were supplied by Phillip; the other chicken photo is credited to Tonmoy via the [Google Maps photo listing](https://share.google/1v4LnBQbAFAkHZ6tR). The three photos are bundled for offline display with stable resource names, with reference captions in the gallery. They are not presented as team-owned visit photos. The Fry uses the illustrative map placeholder and its saved address for directions.

### Google Maps setup

To enable live maps, enable Maps SDK for Android in a billing-enabled Google Cloud project and add `MAPS_API_KEY=your_key` to your local `local.properties` (do not commit it). Restrict the key to the Maps SDK for Android and the app package and signing certificate. See [Google's API key guidance](https://developers.google.com/maps/documentation/android-sdk/get-api-key). The full-map screen displays a marker based on the saved street address when Android's geocoder returns a match. The marker is approximate. The location button uses foreground approximate-location permission. A missing key keeps the static preview and does not block builds. Get Directions uses the phone's approximate location and the saved address to open Google Maps. If location is unavailable or permission is denied, the app keeps the map screen open and explains why.
