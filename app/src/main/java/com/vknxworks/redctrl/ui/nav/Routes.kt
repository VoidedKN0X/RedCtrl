package com.vknxworks.redctrl.ui.nav

import kotlinx.serialization.Serializable

// Tabs
@Serializable data object HomeRoute
@Serializable data object CommunitiesRoute
@Serializable data object InboxRoute

// Opened from the profile picture: the You page, and Settings from there
@Serializable data object YouRoute
@Serializable data object SettingsRoute
@Serializable data object FiltersRoute
@Serializable data object BlockedRoute
@Serializable data object HistoryRoute

/** Saved, hidden or upvoted posts. */
@Serializable data class ListRoute(val what: String)

/** Your Reddit app (the first screen when there's no client id yet), and signing in. */
@Serializable data object SetupRoute
@Serializable data object SignInRoute

/** A post by id; [comment]: just the thread from that comment, with [context] parents (-1: none). */
@Serializable data class PostRoute(val id: String, val comment: String? = null, val context: Int = -1)
@Serializable data class SubredditRoute(val name: String, val sort: String? = null)
@Serializable data class AboutRoute(val name: String)
@Serializable data class UserRoute(val name: String)
@Serializable data class MultiRoute(val path: String, val name: String)
@Serializable data class SearchRoute(val query: String? = null, val within: String? = null)
@Serializable data class SubmitRoute(val subreddit: String? = null)
@Serializable data class MessageRoute(val to: String? = null)

/** Writing a reply to [parent] (a post, comment or message), or editing your own text; [key]: what to do after. */
@Serializable data class ReplyRoute(val parent: String, val key: String)
@Serializable data class EditRoute(val fullname: String, val text: String, val key: String)

/** The full-screen viewers (what they show is in the container under [key]). */
@Serializable data class ImagesRoute(val key: String)
@Serializable data class VideoRoute(val key: String, val from: String)
