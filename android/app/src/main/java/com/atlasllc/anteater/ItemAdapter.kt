package com.atlasllc.anteater

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

/** Rows for the Downloads and Library tabs. Actions are real buttons, built per row from its status. */
class ItemAdapter(
    private val library: Boolean,
    private val onAction: (DownloadItem, String) -> Unit,
) : ListAdapter<DownloadItem, ItemAdapter.Holder>(Diff) {

    /** Ids of library files that look like copies of another one, marked "Duplicate". */
    var duplicates: Set<String> = emptySet()

    class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val thumb: ImageView = v.findViewById(R.id.r_thumb)
        val kind: TextView = v.findViewById(R.id.r_kind)
        val title: TextView = v.findViewById(R.id.r_title)
        val badge: TextView = v.findViewById(R.id.r_badge)
        val bar: ProgressBar = v.findViewById(R.id.r_bar)
        val meta: TextView = v.findViewById(R.id.r_meta)
        val actions: FlowLayout = v.findViewById(R.id.r_actions)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.row_item, parent, false))

    override fun onBindViewHolder(h: Holder, position: Int) {
        val it = getItem(position)
        val ctx = h.itemView.context
        h.kind.text = when (it.kind) { "music" -> "♪"; "video" -> "▶"; else -> "◆" }
        h.title.text = it.title ?: it.savedName ?: it.url
        val pic = if (it.status == DlStatus.DONE) it.savedUri else null
        Thumbs.load(h.thumb, pic,
            onNone = { h.thumb.visibility = View.GONE; h.kind.visibility = View.VISIBLE },
            onShown = { h.thumb.visibility = View.VISIBLE; h.kind.visibility = View.GONE })
        val badge = when {
            library && it.favourite -> "★"
            library && it.id in duplicates -> "Duplicate"
            !library -> when (it.status) {
                DlStatus.RUNNING -> "Chewing"
                DlStatus.QUEUED -> "Waiting"
                DlStatus.PAUSED -> "Paused"
                DlStatus.FAILED -> "Failed"
                DlStatus.DONE -> "Done"
            }
            else -> null
        }
        h.badge.visibility = if (badge == null) View.GONE else View.VISIBLE
        h.badge.text = badge
        h.bar.visibility = if (!library && (it.status == DlStatus.RUNNING || it.status == DlStatus.PAUSED)) View.VISIBLE else View.GONE
        h.bar.isIndeterminate = it.status == DlStatus.RUNNING && it.percent < 0
        if (it.percent >= 0) h.bar.progress = (it.percent * 10).toInt()
        h.meta.setTextColor(ContextCompat.getColor(ctx, if (it.status == DlStatus.FAILED) R.color.danger else R.color.text_muted))
        h.meta.text = meta(it)

        h.actions.removeAllViews()
        val acts = if (library) listOf("open", "share", "fav", "info", "delete") else when (it.status) {
            DlStatus.RUNNING -> listOf("pause", "cancel")
            DlStatus.QUEUED -> listOf("pause", "cancel")
            DlStatus.PAUSED -> listOf("resume", "cancel")
            DlStatus.FAILED -> listOf("retry", "remove")
            DlStatus.DONE -> listOf("open", "share", "remove")
        }
        acts.forEach { a ->
            val tv = LayoutInflater.from(ctx).inflate(R.layout.pill, h.actions, false) as TextView
            tv.text = when (a) {
                "open" -> ctx.getString(R.string.open); "share" -> ctx.getString(R.string.share)
                "fav" -> if (it.favourite) "★ Saved" else "☆ Favourite"
                "info" -> ctx.getString(R.string.info); "delete" -> ctx.getString(R.string.delete)
                "pause" -> ctx.getString(R.string.pause); "resume" -> ctx.getString(R.string.resume)
                "retry" -> ctx.getString(R.string.retry); "cancel" -> ctx.getString(R.string.cancel)
                else -> "Remove from list"
            }
            if (a == "delete" || a == "cancel") tv.setTextColor(ContextCompat.getColor(ctx, R.color.danger))
            tv.onTap { onAction(it, a) }
            h.actions.addView(tv)
        }
    }

    private fun meta(it: DownloadItem): String {
        val parts = mutableListOf<String>()
        it.site?.let { s -> parts += s }
        when (it.status) {
            DlStatus.RUNNING -> {
                if (it.percent >= 0) parts += "${it.percent.toInt()}%"
                if (it.totalBytes > 0) parts += "${Sizes.human((it.totalBytes * it.percent.coerceAtLeast(0f) / 100).toLong())} of ${Sizes.human(it.totalBytes)}"
                if (it.speed > 0) parts += "${Sizes.human(it.speed)}/s"
                if (it.etaSeconds > 0) parts += Sizes.time(it.etaSeconds) + " left"
            }
            DlStatus.DONE -> {
                if (it.sizeBytes > 0) parts += Sizes.human(it.sizeBytes)
                if (it.finishedAt > 0) parts += DateUtils.getRelativeTimeSpanString(it.finishedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
            }
            else -> it.note?.let { n -> parts += n }
        }
        if (it.status == DlStatus.FAILED || it.status == DlStatus.PAUSED || it.status == DlStatus.QUEUED) {
            parts += if (it.audioOnly) it.audioFormat.uppercase() else if (it.height > 0) "${it.height}p" else "Best"
        }
        return parts.joinToString(" · ")
    }

    object Diff : DiffUtil.ItemCallback<DownloadItem>() {
        override fun areItemsTheSame(a: DownloadItem, b: DownloadItem) = a.id == b.id
        override fun areContentsTheSame(a: DownloadItem, b: DownloadItem) = a == b
    }
}
