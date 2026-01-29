# 🔔 Fixing Notification Delays in Background

You are experiencing delays when receiving notifications in the background because Android puts apps into "Doze mode" to save battery. By default, FCM messages are sent with "Normal" priority, which means Android may delay them until the device wakes up.

To fix this, you **MUST** update your backend (Cloud Functions or Server) to send messages with **High Priority**.

## 🚀 Step 1: Update Your Cloud Function (Backend)

Wherever you are sending the notification (likely in `index.js` or `index.ts` of your Firebase Functions), you need to add the `priority` field.

### If you are using the Legacy HTTP API or older Admin SDK:

```javascript
const payload = {
    notification: {
        title: "New Session Request",
        body: "Student wants to connect",
    },
    data: {
        type: "instant_booking",
        bookingId: "12345",
        // ... other data
    },
    // 🔥 ADD THIS LINE:
    priority: "high" 
};

admin.messaging().sendToDevice(token, payload);
```

### If you are using the New v1 HTTP API (Recommended):

```javascript
const message = {
    token: registrationToken,
    notification: {
        title: "New Session Request",
        body: "Student wants to connect",
    },
    data: {
        type: "instant_booking",
        bookingId: "12345",
    },
    // 🔥 ADD THIS BLOCK:
    android: {
        priority: "high",
        notification: {
            channelId: "advisor_session_alerts", // Matches your Android Channel ID
            priority: "high",
            defaultSound: true,
            visibility: "public"
        }
    },
    apns: {
        payload: {
            aps: {
                contentAvailable: true, // Important for iOS background
            },
        },
    },
};

admin.messaging().send(message);
```

## 💡 Why "Instant" works when App is Open?

I noticed you are using `AdvisorAlertManager` which listens directly to Firestore (`db.collection("notifications")`).
- **App Open**: This listener is active and receives updates instantly via the socket connection.
- **App Closed**: This listener is KILLED. You rely 100% on FCM.

I have moved `AdvisorAlertManager` to `MainActivity`. This means now, **as long as the app is open (even if you are on the Profile tab)**, you will get instant notifications. Previously, it only worked on the Home tab.

## 📱 Android Side Optimizations Done

I have already optimized the Android app to handle these high-priority messages:
1.  **WakeLock**: The app creates a WakeLock for 3 seconds when a message arrives to ensure the CPU doesn't sleep before showing the notification.
2.  **Foreground Handling**: `AdvisorAlertManager` now runs in `MainActivity`, covering the whole app lifecycle.
3.  **Channel Priority**: The notification channel is set to `IMPORTANCE_HIGH`.

## ⚠️ Important Note for specific devices (Xiaomi, Oppo, Vivo)

On some Chinese OEM devices, you might need to enable "Autostart" for the app manually in settings, or lock the app in the recent apps list, to ensure background services are not killed aggressively. This is an OS limitation, not a code bug.
