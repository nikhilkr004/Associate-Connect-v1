# How to Fix Notification Delay (Sender Side Changes)

To receive notifications instantly when the app is closed, you **MUST** update the code in your **User App** (or Cloud Function) where you send the notification.

## 1. If you are sending via HTTP (FCM Legacy API)

You must add `"priority": "high"` to the JSON body.

```json
{
  "to": "ADVISOR_FCM_TOKEN",
  "priority": "high",  <-- ADD THIS LINE (Critical for background/killed state)
  "data": {
    "type": "instant_booking",
    "bookingId": "12345",
    "studentName": "Rahul"
  },
  "notification": {
    "title": "New Session Request",
    "body": "Rahul wants to connect",
    "sound": "default",
    "click_action": "FLUTTER_NOTIFICATION_CLICK"
  }
}
```

## 2. If you are using Firebase Admin SDK (Node.js / Cloud Functions)

You must set the Android priority to `high`.

```javascript
const message = {
  token: advisorFcmToken,
  data: {
    type: 'instant_booking',
    bookingId: bookingId
  },
  android: {
    priority: 'high', // <-- ADD THIS (Critical)
    notification: {
      channelId: 'advisor_session_alerts',
      priority: 'high',
      defaultSound: true
    }
  },
  notification: {
    title: 'New Session Request',
    body: 'Student wants to connect'
  }
};

admin.messaging().send(message);
```

## Why is this needed?
- **Normal Priority (Default):** Android delays delivery to save battery if the app is closed.
- **High Priority:** Android wakes up the device immediately to deliver the message.
