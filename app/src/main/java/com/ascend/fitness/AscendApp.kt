package com.ascend.fitness

import android.app.Application
import android.content.Context
import com.ascend.fitness.data.AscendRepository
import com.ascend.fitness.data.db.AppDatabase
import com.ascend.fitness.data.friends.CloudGuild
import com.ascend.fitness.domain.Note
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.notify.AppVisibility
import com.ascend.fitness.notify.GuildSync
import com.ascend.fitness.notify.Notifier
import com.ascend.fitness.notify.NotifyPrefs
import com.ascend.fitness.notify.ReminderRunner
import com.ascend.fitness.notify.ReminderWorker
import com.ascend.fitness.notify.RestTimer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class AppContainer(context: Context, inMemory: Boolean = false) {
    val db: AppDatabase = AppDatabase.create(context, inMemory)
    val repository = AscendRepository(db)
    val guild = CloudGuild(context)
    val notifyPrefs = NotifyPrefs(context)
    val notifier = Notifier(context, notifyPrefs)
    val restTimer = RestTimer(context, notifyPrefs, notifier)
    val visibility = AppVisibility()
    val guildSync = GuildSync(guild, repository, notifyPrefs)
    val reminders = ReminderRunner(this)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Short System messages for the snackbar, from anywhere in the app. */
    val messages: SharedFlow<String> = _messages

    fun showInApp(message: String) {
        _messages.tryEmit(message)
    }

    /** News that arrives while the app is open goes to the snackbar instead of the notification shade. */
    fun showInApp(note: Note) {
        if (note.lines.size > 1) {
            val tag = Regex("^\\[[A-Z ]+]").find(note.title)?.value
            note.lines.take(3).forEach { showInApp(if (tag != null) "$tag $it" else it) }
        } else if (note.kind == NoteKind.GUILD_ACTIVITY) {
            showInApp(note.title)
        } else {
            showInApp("${note.title}: ${note.body}")
        }
    }
}

class AscendApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        registerActivityLifecycleCallbacks(container.visibility)
        container.notifier.ensureChannels()
        // Reminders are best-effort: never let scheduling stop the app from starting.
        runCatching { ReminderWorker.schedule(this) }
    }
}
