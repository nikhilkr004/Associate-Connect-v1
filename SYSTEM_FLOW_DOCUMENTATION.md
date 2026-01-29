# System Flow Documentation: Calling & Earnings

## 1. Audio & Video Call System Flow

### **Overview**
The calling system uses **ZEGOCloud** for real-time media transmission and **Firebase Firestore** for signaling (call status, user presence) and notifications.

### **Detailed Flow:**

1.  **Initiating the Call**
    *   **Trigger**: Advisor clicks the "Call" button (Video or Audio) on a Booked Slot in `HomeFragment`.
    *   **Code**: `AdvisorBookingAdapter` triggers the click listener.
    *   **Action**: `AdvisorVideoCallActivity` is launched with `BOOKING_ID`, `USER_ID`, `CALL_TYPE`.
    *   **Signaling**:
        *   The app creates a document in the `videoCalls` collection in Firestore via `BookingRepository.initiateCall()`.
        *   This document triggers a **Firebase Cloud Function** (`sendCallNotification`) which sends a High-Priority FCM Notification to the Student.

2.  **Connecting (ZEGOCloud)**
    *   **Activity**: `AdvisorVideoCallActivity.kt`.
    *   **Initialization**: The app initializes `ZegoExpressEngine` using your AppID and AppSign.
    *   **Room Login**: The advisor logs in to a Zego Room (RoomID = `callId`).
    *   **Stream Publishing**:
        *   The Advisor publishes their camera/mic stream using `startPublishingStream()`.
        *   The App listens for the Student's stream using `onRoomStreamUpdate()`.
    *   **UI**: Local video is shown in a texture view; Remote video is shown in the main container.

3.  **During the Call**
    *   **Features**:
        *   **Mute/Video Toggle**: Controlled by Zego API (`muteMicrophone`, `enableCamera`).
        *   **Picture-in-Picture**: If user leaves app, `onUserLeaveHint` triggers PiP mode (Android 8.0+), hiding controls but keeping video active.
        *   **Timer**: A local `CountDownTimer` runs to track session duration.

---

## 2. Earning & Transaction Flow (The "Money" Logic)

### **Overview**
Earnings are calculated **locally** based on call duration and rate, but processed **atomically** on partial-server-side logic (using Firestore Transactions) to ensure data integrity.

### **Detailed Flow:**

1.  **Ending the Call**
    *   **Trigger**: Advisor clicks "End Call".
    *   **Calculation**:
        *   Duration = `(Now - StartTime)`.
        *   Rate = Fetched from `AdvisorDataClass` (e.g., `instantVideoFee` per minute).
        *   **Total Cost** = `(Duration in Minutes) * Rate`.
    *   **Code**: `AdvisorVideoCallActivity.endCall()`.

2.  **Processing the Transaction (Critical Step)**
    *   **Function**: `BookingRepository.completeBookingWithTransaction(...)`.
    *   **Mechanism**: A **Firestore Transaction** runs to ensure all updates happen together or fail together.
    *   **Steps executed in the Transaction**:
        1.  **Read**: Fetches current Student Wallet Balance and Advisor Earnings Info.
        2.  **Calculate**:
            *   Student New Balance = `Old Balance - Total Cost`.
            *   Advisor New Lifetime Earning = `Old Lifetime + Total Cost`.
        3.  **Write (Student)**: Updates `users/{studentId}` wallet balance.
        4.  **Write (Advisor)**: Updates `advisors/{advisorId}` -> `earningsInfo.totalLifetimeEarnings`.
        5.  **Write (Booking)**: Marks `instant_bookings/{bookingId}` as `completed`, saves `sessionAmount` and `callDuration`.
        6.  **Audit Logs**:
            *   Creates a `DEBIT` transaction in `users/{studentId}/transactions`.
            *   Creates a `CREDIT` transaction in `advisors/{advisorId}/transactions`.

3.  **Visualization (Dashboard)**
    *   **Files**: `DashboardViewModel.kt`, `DashboardFragment.kt`.
    *   **Lifetime Earnings**:
        *   The ViewModel listens to the `advisors/{advisorId}` document. 
        *   As soon as the Transaction completes (Step 2), Firestore pushes the new `totalLifetimeEarnings` to the app.
        *   Displayed in the "Total Earnings" card.
    *   **Today's Earnings**:
        *   The ViewModel listens to the `transactions` subcollection.
        *   It filters for `type == "CREDIT"` AND `timestamp >= Today Midnight`.
        *   It sums these up to show the accurate "Today's Earning".
    *   **Graph**:
        *   Fetches all transactions, groups them by Date, and plots the `amount` on the Y-axis.

### **Summary of Safety**
*   **No Free Calls**: The transaction fails if the user doesn't have enough balance (logic inside `completeBookingWithTransaction`).
*   **No Data Mismatch**: Because the Student Balance Deduction and Advisor Earning Addition happen in the **same transaction**, money is never "lost" or "created" incorrectly.
*   **Source of Truth**: The Dashboard always pulls the final calculated number from Firestore, it does not rely on local temporary variables.
