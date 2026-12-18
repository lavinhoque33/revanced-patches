/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5484
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.interaction.cast

import app.reseam.patch.methods

internal const val COPY_ON_WRITE_ARRAY_LIST = "Ljava/util/concurrent/CopyOnWriteArrayList;"

/** A method of the MDX screen manager, whose screens the app lists in its Cast menu. */
internal val screenManagerMarkers = methods("MDX screen manager") {
    returns("V")
    params()
    strings("<unknown ip address>")
}

/**
 * Constructor of the discovery request of a media route provider. The request is active while the Cast menu
 * of the app is open.
 */
internal val discoveryRequestConstructors = methods("Media route discovery request constructor") {
    name("<init>")
    strings("activeScan")
}

/** Terminates the cloud channel: the connection of a session to the lounge on YouTube's servers. */
internal val cloudChannelTerminations = methods("Cloud channel terminate") {
    returns("V")
    strings("clientDisconnectReason")
}

/** Handles the lounge messages of a cloud session. Its class is the listener of the cloud channel. */
internal val cloudSessionMessageHandlers = methods("Cloud session message handler") {
    returns("V")
    paramCount(1)
    strings("firstVideoId")
}

/** Builds the routes of the media route provider of the screens, which the Cast menu lists. */
internal fun mediaRouteProviderRoutes(screenManager: String) = methods("Cast route provider routes") {
    paramCount(0)
    strings("YouTube")
    accesses {
        owner(screenManager)
        type(COPY_ON_WRITE_ARRAY_LIST)
    }
}

/** Connects a cloud session to a screen: connect(screenInfo, playback, sessionState). */
internal fun cloudSessionConnects(channel: String) = methods("Cloud session connect") {
    returns("V")
    paramCount(3)
    param(2, "Lj$/util/Optional;")
    strings("setStatesParams", "remotePlayabilityStatusParams")
    // The session sets the connect parameters of the channel before it connects.
    accesses { owner(channel) }
}
