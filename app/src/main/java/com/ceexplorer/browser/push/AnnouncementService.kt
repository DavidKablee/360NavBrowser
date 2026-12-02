package com.ceexplorer.browser.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Receives announcements from Firebase and refreshes our registration when Firebase rotates the device token. */
class AnnouncementService : FirebaseMessagingService() {
    override fun onNewToken(token: String) = Announcements.registerToken(this, token)

    override fun onMessageReceived(message: RemoteMessage) = Announcements.show(this, message)
}
