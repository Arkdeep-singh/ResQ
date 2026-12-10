# ResQ — Complete Premium UI Redesign Implementation Plan

Transform the ResQ application into a professional, modern, production-quality offline emergency communication app matching the visual design language of the provided reference mockups (warm-white `#FFF9F7` background, primary coral `#E85D4F`, soft diffused shadows, 18-26dp rounded card surfaces, bottom navigation bar, splash screen, and fully redesigned screens 1-8).

## User Review Required

> [!IMPORTANT]
> This plan outlines a comprehensive visual redesign across all 8 app screens, introducing a warm coral/off-white color theme (`#FFF9F7`, `#E85D4F`), premium cards, soft shadows, bottom navigation bar, and splash screen, while strictly preserving 100% of the existing offline communication logic (Bluetooth, Wi-Fi Direct, Room DB, messaging, UUID persistence).

## Open Questions

- None. The design requirements and visual references are explicitly detailed in the prompt and reference images.

## Proposed Changes

### 1. Design System & Theme (`ui/theme/`)
- **[MODIFY] [Color.kt](file:///C:/Users/singh/AndroidStudioProjects/ResQV2/app/src/main/java/com/example/resqv2/ui/theme/Color.kt)**: Establish exact reference colors:
  - Background: `#FFF9F7` (Light warm background), Secondary background: `#FFF1ED`
  - Primary coral: `#E85D4F`, Dark coral: `#D94B40`, Light coral: `#F9DAD4`
  - Text: Primary `#191919`, Secondary `#777777`
  - Surfaces: White `#FFFFFF`, Border `#F0DFDB`
- **[MODIFY] [Theme.kt](file:///C:/Users/singh/AndroidStudioProjects/ResQV2/app/src/main/java/com/example/resqv2/ui/theme/Theme.kt)**: Configure LightColorScheme to use the warm color palette as the default premium interface.

### 2. Navigation & Shell (`ui/navigation/`, `MainActivity.kt`)
- **[NEW / MODIFY] Bottom Navigation Bar**: Implement a persistent premium bottom navigation bar supporting:
  - Home (`HomeScreen`)
  - Messages (`ChatListScreen`)
  - Scan (`ScanOptionsScreen`)
  - Profile (`ProfileScreen`)
- **[MODIFY] [NavGraph.kt](file:///C:/Users/singh/AndroidStudioProjects/ResQV2/app/src/main/java/com/example/resqv2/ui/navigation/NavGraph.kt)**: Add splash screen route and ensure bottom navigation state syncs correctly across screens.

### 3. Screen Redesigns (`ui/screen/`)
- **[NEW] Splash Screen**: Mountain illustration, ResQ logo, "Your Lifeline When Connectivity Fails" tagline, and smooth entry into Home.
- **[MODIFY] HomeScreen**: Header with logo & avatar, green status indicator card ("Ready for Offline Communication"), Module 1 card ("Connect Nearby"), Module 2 card ("Your Conversations"), and bottom nav.
- **[MODIFY] ScanOptionsScreen**: Large premium cards for Bluetooth (Low Power) and Wi-Fi Direct (High Speed) with distinct icons and coral pill buttons.
- **[MODIFY] BluetoothScanScreen & WifiDirectScanScreen**: Discovery status cards, animated scanning states, and beautiful empty state views.
- **[MODIFY] ChatListScreen**: Conversations list with profile avatars, message previews, timestamps, and transport indicators (Bluetooth/Wi-Fi).
- **[MODIFY] ConversationScreen**: Premium chat screen with transport badges, soft warm-grey incoming bubbles, coral-red outgoing bubbles, read receipts/transport icons, and sticky keyboard-aware message composer.
- **[MODIFY] ProfileScreen**: Profile avatar, editable profile name card, and permanent installation UUID card with copy-to-clipboard action.

## Verification Plan

### Automated Tests
- Run Gradle build (`:app:assembleDebug`) to verify complete compilation, dependency resolution, and resource integrity.

### Manual Verification
- Deploy to emulator / physical device to verify navigation flow, bottom bar persistence, splash screen transition, Bluetooth/Wi-Fi scanning, chat messaging, and profile editing.
