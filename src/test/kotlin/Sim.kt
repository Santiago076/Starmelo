import app.lumen.creature.*
import kotlin.random.Random

fun main() {
    val mem = Memory(); mem.resetPersonality(Archetype.CURIOUS)
    val b = Brain(mem, Random(7))
    val counts = HashMap<String, Int>()
    b.onClipPlayed = { counts.merge(it, 1, Int::plus) }
    var closedFrames = 0; var total = 0; var sumOpen = 0f
    val dt = 1f / 60f
    for (i in 0 until 60 * 60) {
        b.update(dt)
        if (!b.asleep) { total++; sumOpen += b.frame.pose.open; if (b.frame.pose.open < 0.3f) closedFrames++ }
    }
    println("awake frames=$total meanOpen=${sumOpen / total} closed%=${100f * closedFrames / total} asleep=${b.asleep}")
    println("distinct clips in 60s: ${counts.size}")
    println(counts.entries.sortedByDescending { it.value }.take(12).joinToString { "${it.key}=${it.value}" })
    println("emotion=${b.frame.emotion} pose=${b.frame.pose}")
}
