package com.ascend.fitness.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascend.fitness.data.friends.FriendRequest
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.ShareCodes
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.Region
import com.ascend.fitness.domain.Tier
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.FriendUi
import com.ascend.fitness.ui.GuildState
import com.ascend.fitness.ui.components.EmptyNote
import com.ascend.fitness.ui.components.KeyValue
import com.ascend.fitness.ui.components.RankBadge
import com.ascend.fitness.ui.components.StatusTag
import com.ascend.fitness.ui.components.SystemBar
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.components.SystemTextField
import com.ascend.fitness.ui.theme.Sys

fun shareText(context: Context, text: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun copyText(context: Context, label: String, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun HunterSnapshot.rankColor() = Color(rank.argb)

// ───────────────────────────── Guild tab ─────────────────────────────

@Composable
fun GuildScreen(
    state: AppState,
    guild: GuildState,
    onRefresh: () -> Unit,
    onSendRequest: (String) -> Unit,
    onImportCard: (String) -> Unit,
    onJoinInvite: (String) -> Unit,
    onRespond: (FriendRequest, Boolean) -> Unit,
    onCancel: (FriendRequest) -> Unit,
    onOpenFriend: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    val context = LocalContext.current
    val me = state.snapshot
    var input by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SystemHeader("Guild", subtitle = "Allied hunters", padH = 0.dp) {
                if (guild.busy) CircularProgressIndicator(Modifier.size(20.dp), color = Sys.Cyan, strokeWidth = 2.dp)
                else if (guild.configured) IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, "Sync", tint = Sys.Cyan) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, "Guild settings", tint = Sys.Cyan) }
            }
        }
        if (guild.message != null || guild.error != null) {
            item {
                val err = guild.error != null
                SystemPanel(Modifier.fillMaxWidth(), accent = if (err) Sys.Danger else Sys.Success, contentPadding = PaddingValues(12.dp), onClick = onDismissMessage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("[SYSTEM] " + (guild.error ?: guild.message), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("✕", color = Sys.TextDim)
                    }
                }
            }
        }

        // ── Your license
        if (me != null) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Hunter license") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RankBadge(me.rank.label, me.rankColor(), 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(me.name, style = MaterialTheme.typography.titleLarge)
                            Text("Lv. ${me.level} · ${me.title}", style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            SystemLabel("Hunter ID")
                            Text(me.hunterId, style = MaterialTheme.typography.titleMedium, color = Sys.Ice)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SystemButton("Share card", {
                            shareText(context, "My Ascend hunter card — paste it into Guild › Add hunter:\n\n${ShareCodes.encodeCard(me)}", "Share hunter card")
                        }, Modifier.weight(1f), icon = Icons.Filled.Share)
                        SystemButton("Copy ID", { copyText(context, "Hunter ID", me.hunterId) }, Modifier.weight(1f), icon = Icons.Filled.ContentCopy)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (guild.connected) "Guild server online · friends can add you by Hunter ID."
                        else "A card is a snapshot of your stats. Re-share it to update what friends see — or connect a guild server for live sync.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // ── Add hunter
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Add hunter") {
                SystemTextField(
                    input, { input = it },
                    label = if (guild.connected) "Hunter ID or card code" else "Card code or guild invite",
                    placeholder = if (guild.connected) "ABCD-1234" else "ASCEND-CARD1:…",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                val t = input.trim()
                SystemButton(
                    when {
                        ShareCodes.GUILD_PREFIX in t -> "Join guild server"
                        ShareCodes.CARD_PREFIX in t -> "Import card"
                        else -> "Send friend request"
                    },
                    {
                        when {
                            ShareCodes.GUILD_PREFIX in t -> onJoinInvite(t)
                            ShareCodes.CARD_PREFIX in t -> onImportCard(t)
                            else -> onSendRequest(t)
                        }
                        input = ""
                    },
                    Modifier.fillMaxWidth(),
                    filled = true,
                    icon = Icons.Filled.PersonAdd,
                    enabled = t.isNotEmpty() && !guild.busy && (guild.connected || ShareCodes.CARD_PREFIX in t || ShareCodes.GUILD_PREFIX in t),
                )
                if (!guild.configured) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "No guild server yet. Card codes work fully offline. For live friend requests, set up a free Firebase project once (Settings › Guild server) and share its invite code with friends.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // ── Requests
        if (guild.incoming.isNotEmpty()) {
            item { SystemLabel("Incoming requests", color = Sys.Gold) }
            items(guild.incoming, key = { "in-" + it.id }) { r ->
                SystemPanel(Modifier.fillMaxWidth(), accent = Sys.Gold, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.fromName, style = MaterialTheme.typography.titleMedium)
                            Text(r.fromHunterId, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onRespond(r, false) }) { Text("DECLINE", color = Sys.TextDim) }
                        SystemButton("Accept", { onRespond(r, true) }, accent = Sys.Gold, filled = true)
                    }
                }
            }
        }
        if (guild.outgoing.isNotEmpty()) {
            item { SystemLabel("Pending · sent", color = Sys.CyanSoft) }
            items(guild.outgoing, key = { "out-" + it.id }) { r ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${r.toName} · ${r.toHunterId}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onCancel(r) }) { Text("CANCEL", color = Sys.TextDim) }
                }
            }
        }

        // ── Rankings
        item { SystemLabel("Guild rankings · ${state.friends.size + 1} hunters", color = Sys.CyanSoft) }
        val board = buildList {
            me?.let { add(Triple<String?, HunterSnapshot, Long>(null, it, it.updatedAt)) }
            state.friends.forEach { add(Triple(it.key, it.snapshot, it.updatedAt)) }
        }.sortedWith(compareByDescending<Triple<String?, HunterSnapshot, Long>> { it.second.totalXp })
        items(board, key = { it.first ?: "me" }) { (key, s, updated) ->
            val pos = board.indexOfFirst { it.first == key } + 1
            LeaderRow(pos, s, isMe = key == null, updatedAt = updated, now = state.now) { key?.let(onOpenFriend) }
        }
        if (state.friends.isEmpty()) {
            item { EmptyNote("No allies yet. Share your card or Hunter ID to recruit a party.") }
        }
    }
}

@Composable
private fun LeaderRow(pos: Int, s: HunterSnapshot, isMe: Boolean, updatedAt: Long, now: Long, onClick: () -> Unit) {
    SystemPanel(
        Modifier.fillMaxWidth(),
        accent = if (isMe) Sys.Cyan else Sys.Line,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = if (isMe) null else onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "#$pos", style = MaterialTheme.typography.titleLarge,
                color = when (pos) { 1 -> Sys.Gold; 2 -> Color(0xFFCBD5E1); 3 -> Color(0xFFD97706); else -> Sys.TextDim },
                modifier = Modifier.width(40.dp),
            )
            RankBadge(s.rank.label, s.rankColor(), 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name + if (isMe) "  (you)" else "", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${s.title} · ${s.weekStreak}w streak",
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Lv. ${s.level}", style = MaterialTheme.typography.titleMedium, color = Sys.Ice)
                Text("${Fmt.xp(s.totalXp)} XP", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ───────────────────────────── Friend detail ─────────────────────────────

@Composable
fun FriendDetailScreen(
    state: AppState,
    friend: FriendUi?,
    onBack: () -> Unit,
    onRemove: (FriendUi) -> Unit,
) {
    val me = state.snapshot
    var confirm by remember { mutableStateOf(false) }
    if (friend == null) {
        Column(Modifier.fillMaxSize()) {
            SystemHeader("Hunter", leading = { BackButton(onBack) })
            EmptyNote("This hunter is no longer in your guild.", Modifier.padding(16.dp))
        }
        return
    }
    val s = friend.snapshot
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SystemHeader(s.name, subtitle = "${s.hunterId} · ${if (friend.source == "cloud") "live sync" else "card"} · updated ${Fmt.ago(friend.updatedAt, state.now)}", leading = { BackButton(onBack) }, padH = 0.dp) }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Status window", accent = s.rankColor()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RankBadge(s.rank.label, s.rankColor(), 64.dp, pulse = s.rank.ordinal >= 4)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.rank.designation.uppercase(), style = MaterialTheme.typography.labelLarge, color = s.rankColor())
                        Text("Lv. ${s.level}", style = MaterialTheme.typography.headlineMedium, color = Sys.Ice)
                        Text(s.title, style = MaterialTheme.typography.bodyMedium, color = Sys.Gold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    KeyValue("Raids", s.totalWorkouts.toString(), Modifier.weight(1f))
                    KeyValue("Streak", "${s.weekStreak} wk", Modifier.weight(1f))
                    KeyValue("Last raid", Fmt.ago(s.lastWorkoutAt, state.now), Modifier.weight(1f))
                }
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Muscle ranks") {
                DualBody(
                    fill = { m -> s.tierOf(m).let { if (it == Tier.UNRANKED) Color(0xFF223049) else tierColor(it) } },
                    glow = { m -> tierGlow(s.tierOf(m)) },
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    SystemLabel("Muscle", Modifier.weight(1f))
                    SystemLabel("Them", Modifier.width(56.dp))
                    SystemLabel("You", Modifier.width(56.dp))
                }
                Region.entries.forEach { region ->
                    SystemLabel(region.name, Modifier.padding(top = 8.dp, bottom = 2.dp), color = Sys.CyanSoft)
                    Muscle.entries.filter { it.region == region }.forEach { m ->
                        val them = s.tierOf(m)
                        val mine = state.progress.muscle(m).tier
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.displayName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TierCell(them, Modifier.width(56.dp))
                            TierCell(mine, Modifier.width(56.dp))
                        }
                    }
                }
            }
        }
        if (me != null) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Stat comparison", accent = Sys.Violet) {
                    s.stats.zip(me.stats).forEach { (t, y) ->
                        val max = maxOf(t.second, y.second, 1).toFloat()
                        Column(Modifier.padding(vertical = 5.dp)) {
                            Row {
                                Text(t.first, style = MaterialTheme.typography.titleSmall, color = Sys.Ice, modifier = Modifier.weight(1f))
                                Text("${s.name.take(10)} ${t.second}  ·  you ${y.second}", style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(Modifier.height(3.dp))
                            SystemBar(t.second / max, color = Sys.Violet, height = 6.dp)
                            Spacer(Modifier.height(2.dp))
                            SystemBar(y.second / max, color = Sys.Cyan, height = 6.dp)
                        }
                    }
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendDot(Sys.Violet, s.name)
                        LegendDot(Sys.Cyan, "You")
                    }
                }
            }
        }
        if (s.topLifts.isNotEmpty()) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Top lifts · estimated 1RM", accent = Sys.Gold) {
                    s.topLifts.forEach { l ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(l.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(Fmt.weight(l.e1rmKg, state.useLbs), style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
                        }
                    }
                }
            }
        }
        if (s.weeklySets.isNotEmpty()) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Their week") {
                    Flow {
                        s.weeklySets.entries.sortedByDescending { it.value }.forEach { (k, v) ->
                            val m = Muscle.fromName(k) ?: return@forEach
                            StatusTag("${m.displayName} ${Fmt.sets(v)}", Sys.CyanSoft)
                        }
                    }
                }
            }
        }
        item {
            SystemButton("Remove from guild", { confirm = true }, Modifier.fillMaxWidth(), accent = Sys.Danger, icon = Icons.Filled.Delete)
        }
    }
    if (confirm) {
        SystemDialog(
            title = "Remove ${s.name}?",
            text = if (friend.source == "cloud") "This ends the friendship on the guild server for both of you." else "Their card will be deleted from this device.",
            confirm = "Remove", danger = true,
            onConfirm = { confirm = false; onRemove(friend) },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun TierCell(t: Tier, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Text(
            t.label,
            style = MaterialTheme.typography.titleSmall,
            color = if (t == Tier.UNRANKED) Sys.TextMute else Sys.Void,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(34.dp).clip(RoundedCornerShape(3.dp))
                .background(if (t == Tier.UNRANKED) Color(0xFF16233A) else tierColor(t))
                .padding(vertical = 1.dp),
        )
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Sys.TextDim)
    }
}
