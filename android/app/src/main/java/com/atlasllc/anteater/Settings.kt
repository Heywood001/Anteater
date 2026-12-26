package com.atlasllc.anteater

import android.content.Context

/** The choices on the Settings tab, kept on the phone. */
class Settings(ctx: Context) {
    private val p = ctx.getSharedPreferences("anteater", Context.MODE_PRIVATE)

    var audioOnly: Boolean
        get() = p.getBoolean("audio_only", false)
        set(v) = p.edit().putBoolean("audio_only", v).apply()

    /** 0 means Best. */
    var height: Int
        get() = p.getInt("height", 0)
        set(v) = p.edit().putInt("height", v).apply()

    /** "mp3" or "m4a". */
    var audioFormat: String
        get() = p.getString("audio_format", "mp3") ?: "mp3"
        set(v) = p.edit().putString("audio_format", v).apply()

    /** How many links download at the same time (1 to 3). */
    var parallel: Int
        get() = p.getInt("parallel", 1).coerceIn(1, 3)
        set(v) = p.edit().putInt("parallel", v.coerceIn(1, 3)).apply()

    /** "full", "calm" or "off". Calm and off save battery on budget phones. */
    var motion: String
        get() = p.getString("motion", "full") ?: "full"
        set(v) = p.edit().putString("motion", v).apply()

    var haptics: Boolean
        get() = p.getBoolean("haptics", true)
        set(v) = p.edit().putBoolean("haptics", v).apply()

    /** Carry on paused downloads by themselves when Anteater opens again. */
    var autoResume: Boolean
        get() = p.getBoolean("auto_resume", true)
        set(v) = p.edit().putBoolean("auto_resume", v).apply()

    /** Look up qualities and sizes as soon as a link is pasted. */
    var sniff: Boolean
        get() = p.getBoolean("sniff", true)
        set(v) = p.edit().putBoolean("sniff", v).apply()
}
