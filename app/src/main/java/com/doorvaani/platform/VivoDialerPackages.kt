package com.doorvaani.platform

/**
 * Packages OriginOS 7 / Vivo X200T uses for phone, contacts, in-call UI, and call recording.
 * Global X200T builds often ship Google Phone (`com.google.android.dialer`) while the
 * Vivo dialer remains installed as `com.android.dialer` or `com.vivo.dialer`.
 */
object VivoDialerPackages {
    val phoneAndContacts = listOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.vivo.dialer",
        "com.android.contacts",
        "com.android.bbk.contacts",
        "com.vivo.contacts",
        "com.android.phone",
        "com.android.incallui",
        "com.android.server.telecom",
        "com.android.providers.contacts",
        "com.android.providers.telephony",
        "com.vivo.permissionmanager",
        "com.iqoo.secure",
        "com.vivo.abe",
        "com.android.soundrecorder",
        "com.vivo.soundrecorder",
        "com.bbk.recorder"
    )

    /** Folders Vivo Phone writes call recordings into on OriginOS. */
    val recordingPathHints = listOf(
        "record/call",
        "recordings/call",
        "recordings/call recordings",
        "callrecord",
        "call_rec",
        "phonerecord",
        "voicerecorder/calls",
        "通话",
        "录音"
    )
}
