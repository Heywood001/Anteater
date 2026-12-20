package com.atlasllc.anteater

import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.core.content.ContextCompat

/** The changing "feed me" line: jokes about eating links, with an Easter egg now and then. */
object Quips {
    val jokes = listOf(
        "I eat links.", "Feed me a link.", "Links are my favourite snack.", "Tongue out. Video in.", "Slurp. Saved.",
        "Hungry for URLs.", "Breakfast of champions: https://", "I don't do salads. I do links.",
        "One link a day keeps the boredom away.", "My diet is 100% hyperlinks.", "Chew. Chew. Download complete.",
        "Warning: may burp up MP4s.", "Got links? I got appetite.", "Paste it, I'll taste it.",
        "I've never met a link I didn't like.", "Ants are so 2025. Links are the new ants.",
        "I eat links faster than you eat chapati.", "Your link, my lunch.", "No pop-ups. Just appetite.",
        "Links in, files out. That's the recipe.", "Night bundles were made for me.", "I don't sleep. I digest.",
        "Some collect stamps. I collect links.", "Long link? Long slurp.", "Short link? Snack size.",
        "Error 404: hunger not found. Kidding.", "I speak fluent https.", "My favourite letters: www.",
        "Copy. Paste. Feast.", "Kenya's hungriest downloader.", "I see links, I eat them.",
        "Still hungry. Always hungry.", "Download speed: hungry.", "Pole pole? Not me. Haraka haraka.",
        "I eat links so you don't have to.", "Matrix rain is just my crumbs.", "Wifi detected. Appetite rising.",
        "Links taste better on a Friday.",
    )
    val eggs = listOf(
        "The Illuminati is watching. They like your taste in links.", "Aliens are on earth. One of them uses Anteater.",
        "The pyramids were built to store links. Probably.", "Area 51 called. They want their download speed back.",
        "There is no spoon. There is only the link.", "Red pill or blue pill? I'll eat both.",
        "Bigfoot is real. He just can't find the download button.", "The moon landing was filmed. I have the MP4.",
        "Birds aren't real. Links are.", "You have been chosen. Feed the hole.",
        "Psst. Type illuminati into the link box.", "Psst. Tap ANTEATER at the top seven times.",
        "The cake is a lie. The link is real.", "I've seen things you wouldn't believe. Mostly cat videos.",
        "Error: reality.exe has stopped responding.", "Somewhere, a UFO is buffering.",
        "The truth is out there. So are your links.", "Don't look behind you. Okay, you can look now.",
        "42. That's it. That's the answer.",
    )

    /** Words that, typed into the link box, make Anteater say something odd. */
    val secret = mapOf(
        "illuminati" to "👁 The Illuminati approves of this link box.",
        "alien" to "👽 Take me to your downloads.",
        "aliens" to "👽 We come in peace. And in MP4.",
        "matrix" to "Wake up. The links have you.",
        "heywood" to "Hey Heywood. Built in Mombasa, eaten everywhere.",
        "42" to "The answer to life, the universe and downloads.",
        "atlas" to "ATLAS CAPITAL LLC. Holding up the internet since 2026.",
        "hungry" to "Me too. Always.",
    )

    private val bagJ = ArrayDeque<String>()
    private val bagE = ArrayDeque<String>()
    private var shown = 0

    /** Next line and whether it's an egg. Goes through every joke before any repeats. */
    fun next(): Pair<String, Boolean> {
        shown++
        if (shown > 1 && (shown % 5 == 0 || Math.random() < 0.08)) {
            if (bagE.isEmpty()) bagE.addAll(eggs.shuffled())
            return bagE.removeFirst() to true
        }
        if (bagJ.isEmpty()) bagJ.addAll(jokes.shuffled())
        return bagJ.removeFirst() to false
    }
}

/** Types a line out letter by letter, holds it, erases it, then types the next one. */
class QuipTicker(private val view: TextView) {
    private val h = Handler(Looper.getMainLooper())
    private var running = false
    private var motionOff = false
    private var line = ""
    private var egg = false
    private var i = 0

    fun start(motion: String) {
        motionOff = motion == "off"
        if (running) return
        running = true
        show("I eat links." to false)
    }

    fun stop() { running = false; h.removeCallbacksAndMessages(null) }

    /** Says something right now (an egg or a secret word), then carries on. */
    fun say(text: String, isEgg: Boolean = true) {
        h.removeCallbacksAndMessages(null)
        if (!running) running = true
        show(text to isEgg)
    }

    private fun show(next: Pair<String, Boolean>) {
        line = next.first; egg = next.second; i = 0
        view.setTextColor(ContextCompat.getColor(view.context, if (egg) R.color.gold else R.color.purple_glow))
        if (motionOff) {
            view.text = line
            h.postDelayed({ if (running) show(Quips.next()) }, 6000)
            return
        }
        type()
    }

    private fun type() {
        if (!running) return
        view.text = line.take(++i) + if (i < line.length) "▌" else ""
        if (i < line.length) h.postDelayed({ type() }, 38)
        else h.postDelayed({ erase() }, if (egg) 4200 else 3000)
    }

    private fun erase() {
        if (!running) return
        val t = view.text
        if (t.isEmpty()) { show(Quips.next()); return }
        view.text = t.subSequence(0, (t.length - 2).coerceAtLeast(0))
        h.postDelayed({ erase() }, 14)
    }
}
