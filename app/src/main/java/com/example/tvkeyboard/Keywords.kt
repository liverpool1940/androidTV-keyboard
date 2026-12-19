package com.example.tvkeyboard

import androidx.compose.runtime.*

// ───────────── 4. Dictionary: sorted array + binary search → O(log n + k), no node objects ─────────────
@Immutable
class Keywords(words: List<String>) {
    private val dict = words.distinct().sorted().toTypedArray()

    fun suggest(prefix: String, max: Int = 5): List<String> {
        if (prefix.isEmpty()) return emptyList()
        var lo = 0
        var hi = dict.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (dict[mid] < prefix) lo = mid + 1 else hi = mid
        }
        val out = ArrayList<String>(max)
        var i = lo
        while (i < dict.size && out.size < max && dict[i].startsWith(prefix)) out.add(dict[i++])
        return out
    }
}

private val WORDS = """
action adventure animation anime biography cartoon classic comedy concert cooking crime documentary
drama family fantasy history horror indie kids musical mystery nature news noir reality romance
science scifi sitcom spy standup sports superhero talkshow thriller travel war western
4k binge channel channels continue dubbed download episode episodes favorites finale free hdr library
live movie movies new offline original originals pause pilot play playlist popular premiere prequel
purchase recent recommended remake rental resume reboot season series sequel show shows spinoff
stream subscription subtitles top trailer trailers trending watch watchlist
amazon apple crunchyroll disney hbo hulu netflix paramount peacock pixar marvel pluto prime roku
spotify tubi twitch youtube
avatar avengers batman breaking friends frozen gladiator godfather harry hobbit inception
interstellar jaws joker jurassic lord matrix minions narnia office potter predator rambo rings rocky
shrek spiderman star stranger superman terminator things thrones titanic trek wars
alien baby beach blood book boy brother castle city country court dark day death detective doctor
dragon dream earth fire forest friend game garden ghost girl god gold heart hero holiday home house
island king knight life love magic man monster moon mountain murder music night ocean pirate planet
police princess queen river robot school sea secret ship soldier song space story summer sun time
wedding winter woman world zombie
burn chase escape fight find follow fly last open run search sing start stop dance build fall rise
break hunt rescue return survive swim wild funny scary epic best award oscar
""".trim().split(Regex("\\s+"))

val DefaultKeywords = Keywords(WORDS)
