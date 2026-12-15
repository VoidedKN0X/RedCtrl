package com.vknxworks.redctrl.data

import com.vknxworks.redctrl.data.crypto.DataKeyStore
import com.vknxworks.redctrl.data.crypto.SealedFile
import com.vknxworks.redctrl.data.reddit.Account
import com.vknxworks.redctrl.data.reddit.AccountStore
import com.vknxworks.redctrl.data.reddit.Post
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A JSON file in the app's private storage, encrypted at rest with the app's data key ([DataKeyStore],
 * [SealedFile]). A sealed file that can't be opened (the key in the phone's secure storage is gone, or the file
 * is damaged) is never overwritten: it's moved aside as `<name>.unreadable` and a new one starts.
 */
class SealedJson<T>(private val dir: File, private val name: String, private val keys: DataKeyStore, private val serializer: KSerializer<T>) {
    private val file = File(dir, name)
    private val tmp = File(dir, "$name.tmp")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Synchronized
    fun read(): T? {
        if (!file.exists()) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        val plain = if (SealedFile.isSealed(bytes)) {
            keys.get(create = false)?.let { k -> runCatching { SealedFile.open(k, bytes) }.getOrNull() } ?: run {
                runCatching { file.renameTo(File(dir, "$name.unreadable.${System.currentTimeMillis()}")) }
                return null
            }
        } else {
            bytes
        }
        return runCatching { json.decodeFromString(serializer, String(plain, Charsets.UTF_8)) }.getOrNull()
    }

    @Synchronized
    fun write(value: T?) {
        runCatching {
            if (value == null) {
                file.delete()
                return
            }
            val plain = json.encodeToString(serializer, value).toByteArray(Charsets.UTF_8)
            val sealed = keys.get(create = true)?.let { SealedFile.sealChecked(it, plain) } ?: return
            SealedFile.writeAtomic(file, tmp, sealed)
        }
    }

    @Synchronized
    fun delete() {
        file.delete()
        tmp.delete()
        dir.listFiles().orEmpty().filter { it.name.startsWith("$name.unreadable") }.forEach { it.delete() }
    }
}

/** The Reddit sign-in (client id, refresh token, name, picture), encrypted on this phone. */
class SealedAccountStore(dir: File, keys: DataKeyStore) : AccountStore {
    private val f = SealedJson(dir, "account.json", keys, Account.serializer())
    override fun load(): Account? = f.read()
    override fun save(a: Account?) = if (a == null) f.delete() else f.write(a)
}

/** A post you opened (History). */
@Serializable
data class Seen(
    val id: String = "",
    val title: String = "",
    val subreddit: String = "",
    val thumbnail: String? = null,
    val nsfw: Boolean = false,
    val at: Long = 0,
)

/** What you opened and searched, on this phone only (the same fields as RedCtrl for Linux's history.json). */
@Serializable
data class History(
    val posts: List<Seen> = emptyList(),
    val searches: List<String> = emptyList(),
    /** Inbox items already notified (fullnames), so a check never repeats one. */
    val notified: List<String> = emptyList(),
) {
    companion object {
        const val MAX_POSTS = 1000
        const val MAX_SEARCHES = 30
        const val MAX_NOTIFIED = 500
    }

    fun opened(s: Seen): History = copy(posts = (listOf(s) + posts.filter { it.id != s.id }).take(MAX_POSTS))

    fun searched(q: String): History {
        val t = q.trim()
        if (t.isEmpty()) return this
        return copy(searches = (listOf(t) + searches.filter { it != t }).take(MAX_SEARCHES))
    }

    fun notifiedNow(names: List<String>): History = copy(notified = (names + notified).distinct().take(MAX_NOTIFIED))
}

/** The history, encrypted on this phone. Reddit isn't asked for it and isn't told. */
class HistoryStore(dir: File, keys: DataKeyStore) {
    private val f = SealedJson(dir, "history.json", keys, History.serializer())
    private val state = MutableStateFlow<History?>(null)
    private val ids = HashSet<String>()

    val flow: StateFlow<History?> = state.asStateFlow()

    fun get(): History {
        state.value?.let { return it }
        synchronized(this) {
            state.value?.let { return it }
            val h = f.read() ?: History()
            ids.clear(); ids += h.posts.map { it.id }
            state.value = h
            return h
        }
    }

    @Synchronized
    fun update(change: (History) -> History) {
        val h = change(get())
        ids.clear(); ids += h.posts.map { it.id }
        state.value = h
        f.write(h)
    }

    fun wasOpened(id: String): Boolean {
        get()
        return synchronized(this) { id in ids }
    }

    fun opened(p: Post, now: Long) = update { it.opened(Seen(p.id, p.title, p.subreddit, p.thumbnail, p.nsfw, now)) }

    /** Everything ("Forgot PIN?"). */
    fun wipe() {
        synchronized(this) {
            f.delete()
            ids.clear()
            state.value = History()
        }
    }
}
