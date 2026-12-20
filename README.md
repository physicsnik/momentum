# Momentum

A lightning-fast, zero-bloat task and habit tracker built with **Jetpack Compose** and **Material 3**. Designed around minimalism, speed, and satisfying tactile feedback.

## ✨ Key Features

- **One-off & Recurring Tasks**: Support for `Once`, `Daily`, `Wkdays`, `Wkends`, and `Weekly` tasks with customizable start dates and recurrence intervals (`Every 1d`, `2d`, etc.).
- **Natural Language Date Parsing**: Type things like *"Buy milk tomorrow"* or *"Gym Friday"* and Momentum automatically schedules them for you.
- **Smart Task Grouping**: Automatically categorizes tasks into **Overdue**, **Due Today**, **Upcoming**, and **Completed Today** (finished tasks stay on the main page until midnight).
- **Swipe Gestures & Haptic Feedback**: Swipe right to complete, swipe left to skip or delete, accompanied by adjustable haptic intensity feedback (`Off`, `Light`, `Medium`, `Strong`).
- **Habit Tracking & Consistency**: 7-day minimal consistency dots and streak counters (`X d`).
- **OLED True Black & Themes**: Custom theme modes (`System`, `Light`, `Dark`, `OLED True Black`) and accent color presets (`Indigo`, `Teal`, `Rose`, `Silver`).
- **Home Screen Widget**: Jetpack Glance widget to check off tasks directly from your home screen.
- **Data Ownership**: Auto-archive options and JSON export/import backup & restore.

## 📂 Project Structure
- `app/src/main/java/com/example/minimaltasks/MainActivity.kt` – App entry point & theme host
- `app/src/main/java/com/example/minimaltasks/model/Task.kt` – Data models (`Task`, `AppSettings`, `ThemeMode`, `HapticIntensity`, etc.)
- `app/src/main/java/com/example/minimaltasks/data/TaskRepository.kt` – Local JSON persistence & smart reset logic
- `app/src/main/java/com/example/minimaltasks/ui/TaskApp.kt` – Material 3 Compose UI (`Today`, `Archive`, `Settings`)
- `app/src/main/java/com/example/minimaltasks/widget/DailyTickWidget.kt` – Jetpack Glance Home Screen Widget

## 📬 Contact
For questions, feedback, or support, reach out at **physicsnik@gmail.com**.
