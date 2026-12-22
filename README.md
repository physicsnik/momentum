# DailyTick (Momentum) v1.4

A lightning-fast, zero-bloat task and habit tracker built with **Jetpack Compose** and **Material 3**. Designed around minimalism, speed, and satisfying tactile feedback, featuring a modern neural aesthetic.

## ✨ Key Features

- **One-off & Recurring Tasks**: Support for `Once`, `Daily`, `Wkdays`, `Wkends`, and `Weekly` tasks with customizable start dates and recurrence intervals.
- **Planned Tasks View**: Dedicated calendar tab showing a recurring habits overview at the beginning, followed by scheduled one-off tasks for the next 30 days with full editing support.
- **Natural Language Date Parsing**: Type things like *"Buy milk tomorrow"* or *"Gym Friday"* and DailyTick automatically schedules them for you.
- **Smart Task Grouping**: Categorizes tasks into **Overdue**, **Due Today**, and **Completed Today**.
- **Swipe Gestures & Haptic Feedback**: Swipe right to complete, swipe left to skip or delete, accompanied by adjustable haptic intensity feedback (`Off`, `Light`, `Medium`, `Strong`).
- **Habit Tracking & Consistency**: 7-day minimal consistency dots and streak counters (`X d`).
- **OLED True Black & Neural Themes**: Custom theme modes (`System`, `Light`, `Dark`, `OLED True Black`) and accent color presets (`Indigo`, `Teal`, `Rose`, `Silver`).
- **Feedback & Rating**: Built-in feedback email launcher and one-tap Play Store rating option in Settings.
- **Home Screen Widget**: Jetpack Glance widget to check off tasks directly from your home screen.
- **Data Ownership**: Auto-archive options and JSON export/import backup & restore.

## 🚀 Version 1.4 Release Highlights
- **Feedback & Rate App Integration**: Dedicated section in Settings for instant user feedback and Play Store ratings.
- **UI Layout & Spacing Polish**: Refined card elevation, surface padding, and responsive touch targets across all screens.
- **Play Store Assets**: Generated high-resolution 512x512 app icon and 1024x500 feature graphic.
- **Signed Production Release**: Updated target SDK 36, versionCode 5, versionName "1.4".

## 📂 Project Structure
- `app/src/main/java/com/xx/minitasks/MainActivity.kt` – App entry point & theme host
- `app/src/main/java/com/xx/minitasks/model/Task.kt` – Data models (`Task`, `AppSettings`, `ThemeMode`, `HapticIntensity`, etc.)
- `app/src/main/java/com/xx/minitasks/data/TaskRepository.kt` – Local JSON persistence & smart reset logic
- `app/src/main/java/com/xx/minitasks/ui/TaskApp.kt` – Material 3 Compose UI (`Today`, `Planned`, `Archive`, `Settings`)
- `app/src/main/java/com/xx/minitasks/widget/DailyTickWidget.kt` – Jetpack Glance Home Screen Widget

## 📬 Contact
For questions, feedback, or support, reach out at **physicsnik@gmail.com**.
