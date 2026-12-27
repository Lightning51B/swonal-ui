package com.swonal.kiosk.ui.views

import com.swonal.kiosk.ui.ConsoleMotion
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.swonal.kiosk.model.AccessoryCatalog
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.net.KioskUiState
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette
import com.swonal.kiosk.ui.MainActivity
import com.swonal.kiosk.ui.history.ReadinessPaths
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

internal class ExerciseBrowser(
    host: MainActivity, owner: LifecycleOwner,
    p: SwonalPalette, ui: KioskUiState, private val search: EditText, private val changePage: (ConsoleMotion) -> Unit,
    private val use: (Exercise) -> Unit
) : MovementPreview(host,owner,p,ui.serverUrl) {
    private val exercises = ui.exercises.sortedBy { it.name.lowercase() }
    private val active = ui.activeExercise?.id
    private val recent = ui.recentSessions.flatMap { session ->
        session.setLogs.filter { it.userId.ifBlank { session.userId } == ui.activeUser?.id }
    }.sortedByDescending { it.timestamp }.map { it.exerciseId }.distinct()
    private var group: String? = null
    private var accessory: String? = null
    private var picked: String? = null
    private val random = row()
    private val query get() = search.text.toString().trim()
    val inGroup get() = group != null || query.isNotEmpty()

    init {
        orientation = VERTICAL
        setPadding(dp(8),dp(8),dp(8),0)
        val input = FrameLayout(host).apply {
            background = tile()
            addView(symbol("search"), FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER_VERTICAL).apply { marginStart=dp(16) })
            search.background = null
            search.textSize = 26f
            search.setPadding(dp(66),0,dp(10),0)
            addView(search,-1,-1)
        }
        random.apply {
            background = tile()
            gravity = Gravity.CENTER
            addView(symbol("shuffle"),dp(40),dp(40))
            addView(label("  Random",24))
            isFocusable = true
        }
        val bar = row()
        bar.flex(input)
        bar.addView(random,LayoutParams(dp(192),-1).apply { marginStart=dp(18) })
        addView(bar,0,LayoutParams(-1,dp(66)))
        body.layoutParams = LayoutParams(-1,-2).apply { topMargin=dp(12) }
        search.doAfterTextChanged { picked = null; render() }
        render()
    }

    fun allGroups() {
        group = null
        picked = null
        search.setText("")
    }

    private fun select(ex: Exercise, firstRow: Int? = null) {
        if (!inGroup) group = ex.muscleGroup
        picked = ex.id
        render(firstRow)
    }

    private var showingResults = false

    fun render(firstRow: Int? = null) {
        if (showingResults != inGroup) {
            showingResults = inGroup
            changePage(if (showingResults) ConsoleMotion.FORWARD else ConsoleMotion.BACK)
        }
        stopDemo()
        body.removeAllViews()
        val available = exercises.filter { accessory == null || accessory == it.accessory }
        val q = query
        val results = available.filter {
            (group.isNullOrEmpty() || group == it.muscleGroup) &&
                (it.name.contains(q,true) || it.muscleGroup.contains(q,true))
        }
        val current = results.firstOrNull { it.id == picked } ?: results.firstOrNull()
        random.isEnabled = results.isNotEmpty()
        random.alpha = if (results.isEmpty()) .45f else 1f
        random.setOnClickListener {
            val skip = if (inGroup) current?.id else active
            results.filter { it.id != skip }.ifEmpty { results }.randomOrNull()?.let { select(it) }
        }
        renderHeader()
        if (!inGroup) groups(available)
        else if (current != null) detail(results,current,firstRow)
        else body.addView(label("No matching movements. Try another accessory or search.",24,true))
        (parent?.parent as? ScrollView)?.scrollTo(0,0)
    }

    private fun renderHeader() {
        val title = group?.takeIf { it.isNotEmpty() } ?: if (query.isEmpty()) "All movements" else "Search results"
        if (inGroup) body.addView(consoleBack(host,p,"All muscle groups",density*.88f,::allGroups),-2,dp(48))
        val header = row()
        if (inGroup) {
            header.flex(label(title,38))
            header.addView(label("Accessory   ",20,true))
        } else header.flex(label("Accessory",26,true))
        header.addView(accessories(),dp(if (inGroup) 245 else 308),dp(56))
        body.addView(header,-1,dp(if (inGroup) 60 else 90))
        rule()
    }

    private fun accessories() = label((accessory?.let { AccessoryCatalog.label(it,true) } ?: "All accessories") + "    ⌄",
        if (inGroup) 21 else 25).apply {
        background = tile()
        gravity = Gravity.CENTER
        isFocusable = true
        setOnClickListener {
            val options = listOf<String?>(null) + exercises.map { it.accessory }.distinct()
            PopupMenu(host,this).apply {
                options.forEachIndexed { i, key -> menu.add(0,i,0,key?.let { AccessoryCatalog.label(it) } ?: "All accessories") }
                setOnMenuItemClickListener { accessory = options[it.itemId]; picked = null; render(); true }
                show()
            }
        }
    }

    private fun groups(available: List<Exercise>) {
        body.addView(label("Muscle groups",42),-1,dp(88))
        val names = available.map { it.muscleGroup }.distinct().sorted() + ""
        names.chunked(2).forEach { pair ->
            val line = row()
            pair.forEachIndexed { i, name ->
                val button = row().apply {
                    background = p.elevatedPillDrawable(density, 16f)
                    setPadding(dp(10),dp(6),dp(16),dp(6))
                    addView(if (name.isEmpty()) symbol("HANDLES") else ExerciseFigure(host,name),dp(135),-1)
                    flex(label(name.ifEmpty { "All movements" },32),8)
                    addView(label("›",42))
                    isFocusable = true
                    setOnClickListener { group = name; picked = null; render() }
                }
                line.flex(button, i*18)
            }
            if (pair.size == 1) line.flex(View(host),18)
            body.addView(line,LayoutParams(-1,dp(165)).apply { bottomMargin=dp(18) })
        }
        val last = recent.mapNotNull { id -> available.find { it.id == id } }.take(2)
        if (last.isNotEmpty()) {
            rule()
            body.addView(label("Recently used",38),-1,dp(76))
            movements(last.map { PreviewMove(it) },null,null) { i,_ -> select(last[i]) }
        }
    }

    private fun detail(items: List<Exercise>, ex: Exercise, firstRow: Int?) {
        val action = label("Use exercise",30).apply {
            gravity = Gravity.CENTER
            background = p.accentPillDrawable(density,14f)
            setTextColor(Color.WHITE)
            isFocusable = true
            setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,com.swonal.kiosk.R.drawable.ic_chevron_right,0)
            setPadding(dp(34),0,dp(10),0)
            setOnClickListener { if (isShown) use(ex) }
        }
        showMovement(items.map { PreviewMove(it) },items.indexOf(ex),firstRow,action) { i,first -> select(items[i],first) }
    }
}

internal data class PreviewMove(
    val exercise: Exercise?,
    val accessory: String = exercise?.accessory.orEmpty(),
    val cue: String? = exercise?.notes,
    val target: String? = null,
    val setup: String? = null
)

internal open class MovementPreview(
    protected val host: MainActivity, private val owner: LifecycleOwner, protected val p: SwonalPalette,
    private val server: String
) : LinearLayout(host) {
    protected val density = resources.displayMetrics.density
    protected val body = LinearLayout(host).apply { orientation = VERTICAL }
    private var video: Job? = null
    init {
        orientation = VERTICAL
        addView(body,-1,-2)
    }

    protected fun dp(n: Int) = (n * density).toInt()
    protected fun row() = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
    protected fun tile() = GradientDrawable().apply {
        setColor(p.bgElevated)
        setStroke(dp(1), 0x888092ab.toInt())
        cornerRadius = dp(14).toFloat()
    }
    protected fun label(value: String, size: Int, muted: Boolean = false) = TextView(host).apply {
        text = value
        textSize = size.toFloat()
        typeface = if (muted) SwonalFonts.sansBold(context) else SwonalFonts.sansExtraBold(context)
        setTextColor(if (muted) p.textMuted else p.textPrimary)
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    protected fun LinearLayout.flex(view: View, gap: Int = 0) =
        addView(view, LayoutParams(0, -1, 1f).apply { marginStart = dp(gap) })

    protected fun rule() = body.addView(View(host).apply { setBackgroundColor(0x888092ab.toInt()) },
        LayoutParams(-1,dp(2)).apply { topMargin = dp(14); bottomMargin = dp(14) })

    fun stopDemo() {
        video?.cancel()
        video = null
    }

    override fun onDetachedFromWindow() {
        stopDemo()
        super.onDetachedFromWindow()
    }

    fun showMovement(items: List<PreviewMove>, index: Int, firstRow: Int?, action: View,
                     inspect: ((Int) -> Unit)? = null, pick: (Int,Int) -> Unit) {
        val move = items[index]
        val ex = move.exercise
        if (ex != null) host.resolveMediaUrl(server,ex.mediaUrl)?.let { demo(it) }
        val title = row()
        title.flex(label(ex?.name ?: "Movement unavailable",36))
        title.addView(symbol(move.accessory),dp(48),dp(44))
        title.addView(label("  "+AccessoryCatalog.label(move.accessory,true),21,true))
        body.addView(title,-1,dp(84))
        move.cue?.takeIf { it.isNotBlank() }?.let { body.addView(label(it,23,true)) }
        move.setup?.let { body.addView(label(it, 21, true), -1, dp(44)) }
        if (inspect != null && ex != null) {
            body.addView(label("${move.target}   ·   Review setup  ›",22).apply {
                setTextColor(p.accentInk)
                isFocusable = true
                setOnClickListener { inspect(index) }
            },-1,dp(56))
        }
        body.addView(action,LayoutParams(-1,dp(66)).apply { topMargin = dp(14) })
        rule()
        movements(items,index,firstRow,pick)
    }

    fun resetContent() {
        stopDemo()
        body.removeAllViews()
    }

    protected fun movements(items: List<PreviewMove>, selected: Int?, firstRow: Int?, pick: (Int,Int) -> Unit) {
        val h = dp(if (selected == null || items.firstOrNull()?.target != null) 76 else 56)
        val list = ListView(host).apply {
            background = tile()
            divider = android.graphics.drawable.ColorDrawable(0x888092ab.toInt())
            dividerHeight = dp(1)
            isNestedScrollingEnabled = true
            adapter = object : BaseAdapter() {
                override fun getCount() = items.size
                override fun getItem(position: Int) = items[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val move = items[position]
                    val line = row()
                    line.layoutParams = android.widget.AbsListView.LayoutParams(-1,h)
                    val chosen = selected == position
                    if (chosen) line.setBackgroundColor(0x227a90bb)
                    line.addView(View(host).apply { if (chosen) setBackgroundColor(p.accentPrimary) },dp(7),-1)
                    val text = LinearLayout(host).apply {
                        orientation = VERTICAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(label(move.exercise?.name ?: "Movement unavailable",if (move.target==null) 26 else 23).apply { maxLines=1 })
                        move.target?.let { addView(label(it,17,true).apply { maxLines=1 }) }
                    }
                    line.flex(text,16)
                    line.addView(symbol(move.accessory),dp(46),dp(38))
                    line.addView(label("   "+AccessoryCatalog.label(move.accessory,true),20,true),dp(156),-1)
                    line.addView(label("›",34),dp(38),-1)
                    return line
                }
            }
            setOnItemClickListener { _,_,position,_ -> pick(position, firstVisiblePosition) }
            val index = selected ?: 0
            setSelection(firstRow ?: if (index < 8) 0 else index - 3)
        }
        body.addView(list,-1,(h+dp(1))*minOf(8,items.size))
        if (items.size>8) body.addView(label("•••    Scroll for more movements  ⌄",21,true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { list.smoothScrollBy(h*6,350) }
        },-1,dp(58))
    }

    internal fun demo(url: String) {
        val media = if (url.substringBefore('?').substringAfterLast('.').lowercase() in listOf("mp4","webm")) {
            val screen = PlayerView(host)
            video = owner.lifecycleScope.launch {
                owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    val player = ExoPlayer.Builder(host).build()
                    try {
                        screen.player = player
                        player.volume = 0f
                        player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
                        host.prepareFormVideo(player,url)
                        player.playWhenReady = true
                        awaitCancellation()
                    } finally {
                        screen.player = null
                        player.release()
                    }
                }
            }
            screen
        } else FormDemoImage(host).apply {
            showDemo(url,owner.lifecycleScope)
            setOnClickListener { togglePlayback() }
        }
        body.addView(media,-1,dp(342))
    }

    protected fun symbol(kind:String) = object : View(host) {
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted
            style = Paint.Style.STROKE
            strokeWidth = 3f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = androidx.core.graphics.PathParser.createPathFromPathData(when(kind) {
            "search" -> "M27 27L37 37M30 17A13 13 0 1 1 4 17A13 13 0 1 1 30 17"
            "shuffle" -> "M4 10H11L28 30H36M31 25L36 30L31 35M4 30H11L28 10H36M31 5L36 10L31 15"
            "BAR" -> "M3 20H37M7 12V28M12 9V31M28 9V31M33 12V28"
            "ROPE" -> "M6 34Q20 -20 34 34M4 34H8M32 34H36"
            "BODYWEIGHT" -> "M6 13H34M20 13V22L10 36M20 22L30 36M20 4V7"
            else -> "M18 10L4 32H36L22 10M9 34H31M24 7A4 4 0 1 1 16 7A4 4 0 1 1 24 7"
        })
        override fun onDraw(canvas: Canvas) {
            val scale = minOf(width,height)/44f
            canvas.translate(width/2f,height/2f)
            canvas.scale(scale,scale)
            canvas.translate(-20f,-20f)
            canvas.drawPath(path,ink)
        }
    }
}

internal class ExerciseFigure(context: android.content.Context, name: String) : View(context) {
    private val full = name == "Full body"
    private val core = name == "Core"
    val side = if (name == "Back" || "Posterior" in name) 1 else 0
    val lower = name.startsWith("Legs")
    val focus = Regex(when(name) {
        "Full body" -> ".*"
        "Upper body" -> "Biceps|delts|pecs|forearms"
        "Arms" -> "Biceps|Triceps|Forearms"
        "Back" -> "traps|back|lats|erectors|cuff"
        "Chest" -> "Pecs"
        "Core" -> "Abs|Obliques"
        "Shoulders" -> "delt"
        else -> "Glutes|Quads|Hamstrings|Adductors"
    },RegexOption.IGNORE_CASE)
    val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    val regions = ReadinessPaths.regions.filter { it.figure == side }.map {
        val box = android.graphics.RectF()
        it.path.computeBounds(box,true)
        val lit = focus.containsMatchIn(it.muscle)
        it.path to RadialGradient(box.centerX(),box.centerY(),maxOf(1f,box.width(),box.height())*.6f,
            if (lit) 0xffe1e7f1.toInt() else 0xff596477.toInt(),
            if (lit) 0xff788498.toInt() else 0xff232c39.toInt(), Shader.TileMode.CLAMP)
    }
    override fun onDraw(canvas: Canvas) {
        val scale = height / when { full -> 309f; lower -> 118f; core -> 106f; else -> 150f }
        canvas.translate(width/2f,0f)
        canvas.scale(scale,scale)
        canvas.translate(-120f,when { full -> -12f; lower -> -138f; core -> -78f; else -> -23f })
        ink.shader = null
        ink.color = 0xff283243.toInt()
        ReadinessPaths.outline.forEach { canvas.drawPath(it,ink) }
        repeat(2) {
            regions.forEach { (path,shader) -> ink.shader=shader; canvas.drawPath(path,ink) }
            canvas.translate(240f,0f)
            canvas.scale(-1f,1f)
        }
    }
}
