# BumpTracker - Project 2

## Project Description
BumpTracker is a pregnancy tracking mobile application developed using Kotlin and Jetpack Compose. The application helps expecting mothers track their pregnancy, record health checks and symptoms, and recognise warning signs early.

Project 2 extends Project 1 with local data storage (Room), cloud features (Firebase Authentication and Firestore), live data from a web API, and phone sensors. Mothers can now find the nearest hospital, get help automatically after a fall, keep a weekly bump diary, and share tips with other mothers.

## SDG Theme
SDG 3: Good Health and Well-being (Target 3.1: reduce maternal mortality).

Many mothers lose their lives because of delays: missing warning signs, not reaching a hospital in time, or no one knowing they need help. BumpTracker reduces these delays with warning-sign checks, a nearest-hospital finder and automatic fall detection.

## Features
* Pregnancy tracking by week and trimester
* Health check with warning-sign alerts
* Appointments, health records and checklists
* Pregnancy-related articles and favourites
* Secure login and registration with Firebase Authentication (strong password rules)
* Local data storage using Room (works offline)
* Community feed using Firebase Firestore (post, like, comment and save)
* Nearby hospitals and clinics from a web API (Overpass API, OpenStreetMap)
* Fall detection using the accelerometer: the phone asks "Are you okay?" and calls the emergency contact if there is no response within 1 minute
* GPS location to find the nearest hospital
* Bump Diary using the camera (weekly bump photos)
* Admin panel to manage articles, topics, symptoms, checklist categories and users
* More than 7 screens with Navigation Compose
* Shared state management using ViewModel
* Custom Material 3 theme

## Technologies Used
* Kotlin
* Jetpack Compose
* Material 3
* Navigation Compose
* ViewModel and StateFlow
* Room Database
* Retrofit and kotlinx.serialization
* Firebase Authentication
* Firebase Firestore
* Google Play Services Location (GPS)
* Android Sensors (accelerometer, camera)
* Android Studio

## Sensors and API
| Component | Used for |
| --- | --- |
| Overpass API (OpenStreetMap) | Live list of nearby hospitals and clinics |
| GPS | Current location for the hospital search |
| Accelerometer | Fall detection (runs even when the app is closed) |
| Camera | Weekly bump photos in Bump Diary |

## Setup Instructions
1. Clone or download this repository.
2. Open the project using Android Studio.
3. Allow Gradle synchronization to complete.
4. Firebase is already set up in `cloud/FirebaseConfig.kt`. To use your own Firebase project, create one, enable **Authentication (Email/Password)** and **Cloud Firestore**, then replace `API_KEY`, `APP_ID` and `PROJECT_ID`.
5. Select an Android emulator or physical device.
6. On the emulator, set a location in **Extended Controls → Location** before searching for hospitals.
7. Click Run to launch the application.
8. Allow the permissions when asked (Location, Notifications, Phone, Camera).
9. Register a new account, or log in as admin:
   * Email: `admin@bump.com`
   * Password: `admin123`

## Student Information
* Name: Dyana binti Azizol
* Matric Number: A216806
* Instructor: Rimaniza
* Course: Mobile Programming

## Video Demonstration
https://youtu.be/PJ-tV6EvUII
