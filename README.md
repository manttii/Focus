# Focus Launcher

Focus is a minimalist Android launcher app designed to reduce screen time and distractions.

## 🏗️ Architecture & Features

- **Launcher Activity**: Replaces the default home screen with a clean, distraction-free interface. Built with Kotlin and modern Android tooling.
- **App Blocking & Limits**: Uses `PACKAGE_USAGE_STATS` to enforce time constraints on other applications.
- **Always-On Display (AOD) Simulation**: Includes a custom lock screen overlay designed for a minimalist experience.
- **Grayscale Mode**: Leverages `WRITE_SECURE_SETTINGS` to remove color from the device, lowering psychological appeal.
- **Notification & Accessibility**: Integrates an Accessibility Service and a Notification Listener to actively manage and intercept distracting apps and notifications.

## 🚀 Getting Started

1. Clone this repository.
2. Open the project in **Android Studio**.
3. Build and install the APK on your device.
4. Set **Focus** as your default Home App in Android Settings.
5. Grant the necessary Accessibility, Usage Data Access, and Notification permissions when prompted.
