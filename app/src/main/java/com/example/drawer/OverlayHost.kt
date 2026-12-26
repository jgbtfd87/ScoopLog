package com.example.drawer

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object OverlayHost {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var windowManager: WindowManager? = null
    private var edgeView: View? = null
    private var drawerView: View? = null
    private var pieView: View? = null
    private var followUpView: View? = null
    private var pickerView: View? = null
    private var selectedTab = Tab.ACTIONS
    private var editingNoteId: String? = null
    private var clipboardListener: ClipboardManager.OnPrimaryClipChangedListener? = null

    fun start(context: Context) {
        val app = context.applicationContext
        val work = Runnable {
            if (!DrawerStatus.isEnabled(app)) return@Runnable
            if (!DrawerStatus.canDrawOverlays(app)) return@Runnable
            appContext = app
            windowManager = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            showEdgeHandle()
            listenForClips(app)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) work.run() else mainHandler.post(work)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        DrawerStatus.setEnabled(context, enabled)
        if (enabled) start(context) else stop()
    }

    fun stop() {
        mainHandler.post {
            hidePanels()
            hideEdgeHandle()
            stopListeningForClips()
            windowManager = null
            appContext = null
        }
    }

    fun openDrawer() {
        mainHandler.post { showDrawer() }
    }

    fun openPie() {
        mainHandler.post { showPie() }
    }

    fun openFollowUp() {
        mainHandler.post { showFollowUp() }
    }

    fun isRunning(): Boolean = edgeView != null

    fun postToMain(work: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) work() else mainHandler.post(work)
    }

    private fun listenForClips(context: Context) {
        if (clipboardListener != null) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            DrawerActions.pasteText(context)
        }
        clipboard.addPrimaryClipChangedListener(listener)
        clipboardListener = listener
        DrawerActions.pasteText(context)
    }

    private fun stopListeningForClips() {
        val context = appContext ?: return
        val listener = clipboardListener ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.removePrimaryClipChangedListener(listener)
        clipboardListener = null
    }

    private fun showEdgeHandle() {
        val wm = windowManager ?: return
        val context = appContext ?: return
        if (edgeView != null) return

        val handle = View(context).apply {
            setBackgroundColor(Color.parseColor("#668EB4FF"))
            setOnTouchListener(EdgePullListener())
        }
        val params = overlayParams(
            width = dp(context, 22),
            height = WindowManager.LayoutParams.MATCH_PARENT,
            gravity = Gravity.START or Gravity.TOP
        )
        wm.addView(handle, params)
        edgeView = handle
    }

    private fun hideEdgeHandle() {
        val wm = windowManager ?: return
        edgeView?.let { view ->
            runCatching { wm.removeView(view) }
        }
        edgeView = null
    }

    private fun showDrawer(focusable: Boolean = false) {
        val wm = windowManager ?: return
        val context = appContext ?: return
        hidePie()
        hideFollowUp()
        hidePicker()
        drawerView?.let { runCatching { wm.removeView(it) } }
        drawerView = null
        DrawerActions.pasteText(context)

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#66000000"))
            setOnClickListener { hideDrawer() }
        }

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F21C1C1E"))
                cornerRadius = dp(context, 28).toFloat()
            }
            setOnClickListener { }
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            textSize = 22f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(title)
        val count = TextView(context).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#8A8A8E"))
            setPadding(0, 0, dp(context, 8), 0)
        }
        header.addView(count)
        header.addView(
            TextView(context).apply {
                text = "⚙"
                textSize = 18f
                setTextColor(Color.parseColor("#D0D0D0"))
                setPadding(dp(context, 8), dp(context, 4), dp(context, 4), dp(context, 4))
                setOnClickListener {
                    hidePanels()
                    DrawerActions.openDrawerSettings(context)
                }
            }
        )
        panel.addView(header)

        val bodyScroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(context, 420)
            )
        }
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll.addView(body)
        panel.addView(bodyScroll)

        val tabs = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2A2A2C"))
                cornerRadius = dp(context, 22).toFloat()
            }
            setPadding(dp(context, 6), dp(context, 6), dp(context, 6), dp(context, 6))
        }
        panel.addView(tabs)

        fun render() {
            body.removeAllViews()
            tabs.removeAllViews()
            when (selectedTab) {
                Tab.ACTIONS -> {
                    title.text = "Actions"
                    count.text = ""
                    fillActions(context, body)
                }
                Tab.CLIPBOARD -> {
                    title.text = "Clipboard"
                    val clips = ClipboardStore.list(context)
                    count.text = "${clips.size} saved"
                    fillClipboard(context, body, clips)
                }
                Tab.NOTES -> {
                    title.text = "Notes"
                    count.text = ""
                    fillNotes(context, body)
                }
            }
            tabs.addView(tabChip(context, "Actions", selectedTab == Tab.ACTIONS) {
                selectedTab = Tab.ACTIONS
                editingNoteId = null
                render()
            })
            tabs.addView(tabChip(context, "Clipboard", selectedTab == Tab.CLIPBOARD) {
                selectedTab = Tab.CLIPBOARD
                editingNoteId = null
                render()
            })
            tabs.addView(tabChip(context, "Notes", selectedTab == Tab.NOTES) {
                selectedTab = Tab.NOTES
                render()
            })
        }
        render()

        val metrics = context.resources.displayMetrics
        val panelParams = FrameLayout.LayoutParams(
            (metrics.widthPixels * 0.88f).toInt(),
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            marginStart = dp(context, 12)
        }
        root.addView(panel, panelParams)

        wm.addView(
            root,
            overlayParams(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.MATCH_PARENT,
                gravity = Gravity.TOP or Gravity.START,
                focusable = focusable
            )
        )
        drawerView = root
    }

    private fun fillActions(context: Context, body: LinearLayout) {
        body.addView(sectionLabel(context, "RECENT APPS"))
        val recents = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        recentApps(context).forEach { app ->
            recents.addView(recentTile(context, app))
        }
        body.addView(recents)

        body.addView(sectionLabel(context, "ACTIONS"))
        val grid = GridLayout(context).apply {
            columnCount = 4
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        actionTiles(context).forEach { tile ->
            grid.addView(actionTile(context, tile))
        }
        body.addView(grid)
        body.addView(
            TextView(context).apply {
                text = "Long-press a slot later. Gear opens drawer settings."
                textSize = 11f
                setTextColor(Color.parseColor("#8A8A8E"))
                gravity = Gravity.CENTER
                setPadding(0, dp(context, 10), 0, 0)
            }
        )
    }

    private fun fillClipboard(context: Context, body: LinearLayout, clips: List<DrawerClip>) {
        if (clips.isEmpty()) {
            body.addView(emptyState(context, "No clips yet", "Copy text and it lands here."))
            return
        }
        body.addView(
            TextView(context).apply {
                text = "Clear unpinned"
                textSize = 13f
                setTextColor(Color.parseColor("#8EB4FF"))
                setPadding(dp(context, 4), dp(context, 4), 0, dp(context, 8))
                setOnClickListener {
                    ClipboardStore.clearUnpinned(context)
                    showDrawer()
                }
            }
        )
        clips.forEach { clip ->
            body.addView(clipCard(context, clip))
        }
    }

    private fun fillNotes(context: Context, body: LinearLayout) {
        val notes = NotesStore.list(context)
        val editing = editingNoteId
        if (editing != null || notes.isEmpty() && editingNoteId == "") {
            fillNoteEditor(context, body, editing)
            return
        }
        body.addView(
            TextView(context).apply {
                text = "New note"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#121417"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FF8EB4FF"))
                    cornerRadius = dp(context, 16).toFloat()
                }
                setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
                setOnClickListener {
                    editingNoteId = ""
                    showDrawer(focusable = true)
                }
            }
        )
        if (notes.isEmpty()) {
            body.addView(emptyState(context, "No notes yet", "Keep addresses, replies, and anything you type often."))
            return
        }
        notes.forEach { note ->
            body.addView(noteCard(context, note))
        }
    }

    private fun fillNoteEditor(context: Context, body: LinearLayout, noteId: String?) {
        val existing = NotesStore.list(context).firstOrNull { it.id == noteId }
        val editor = EditText(context).apply {
            setText(existing?.text.orEmpty())
            hint = "Note"
            setHintTextColor(Color.parseColor("#8A8A8E"))
            setTextColor(Color.WHITE)
            textSize = 15f
            minLines = 5
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2C2C2E"))
                cornerRadius = dp(context, 16).toFloat()
            }
            setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12))
        }
        body.addView(editor)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(context, 10), 0, 0)
        }
        row.addView(smallButton(context, "Save") {
            NotesStore.upsert(context, noteId?.ifBlank { null }, editor.text.toString())
            editingNoteId = null
            showDrawer()
        })
        row.addView(smallButton(context, "Cancel") {
            editingNoteId = null
            showDrawer()
        })
        body.addView(row)
        if (!noteId.isNullOrBlank()) {
            body.addView(
                TextView(context).apply {
                    text = "Delete note"
                    textSize = 13f
                    setTextColor(Color.parseColor("#FF8A80"))
                    setPadding(dp(context, 4), dp(context, 12), 0, 0)
                    setOnClickListener {
                        NotesStore.delete(context, noteId)
                        editingNoteId = null
                        showDrawer()
                    }
                }
            )
        }
        editor.requestFocus()
    }

    private fun clipCard(context: Context, clip: DrawerClip): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2C2C2E"))
                cornerRadius = dp(context, 16).toFloat()
            }
            setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(context, 8)
            layoutParams = params
            addView(
                TextView(context).apply {
                    text = clip.text
                    textSize = 13f
                    setTextColor(Color.WHITE)
                    maxLines = 4
                }
            )
            addView(
                TextView(context).apply {
                    text = if (clip.pinned) "Pinned · tap to paste" else "Tap to paste · hold to pin"
                    textSize = 11f
                    setTextColor(Color.parseColor("#8A8A8E"))
                    setPadding(0, dp(context, 6), 0, 0)
                }
            )
            setOnClickListener {
                DrawerActions.copyText(context, clip.text)
                hideDrawer()
                DrawerActions.toast(context, "Clip copied")
            }
            setOnLongClickListener {
                ClipboardStore.togglePin(context, clip.id)
                showDrawer()
                true
            }
        }
    }

    private fun noteCard(context: Context, note: DrawerNote): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2C2C2E"))
                cornerRadius = dp(context, 16).toFloat()
            }
            setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.topMargin = dp(context, 8)
            layoutParams = params
            addView(
                TextView(context).apply {
                    text = note.text
                    textSize = 13f
                    setTextColor(Color.WHITE)
                    maxLines = 4
                }
            )
            setOnClickListener {
                editingNoteId = note.id
                showDrawer(focusable = true)
            }
            setOnLongClickListener {
                NotesStore.togglePin(context, note.id)
                showDrawer()
                true
            }
        }
    }

    private fun emptyState(context: Context, title: String, detail: String): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(context, 24), 0, dp(context, 12))
            addView(
                TextView(context).apply {
                    text = title
                    textSize = 16f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                }
            )
            addView(
                TextView(context).apply {
                    text = detail
                    textSize = 13f
                    setTextColor(Color.parseColor("#C7C7CC"))
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 8), dp(context, 8), dp(context, 8), 0)
                }
            )
        }
    }

    private fun recentTile(context: Context, app: LaunchApp): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(context, 6), dp(context, 4), dp(context, 6), dp(context, 8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(
                ImageView(context).apply {
                    setImageDrawable(iconFor(context, app.packageName))
                    layoutParams = LinearLayout.LayoutParams(dp(context, 42), dp(context, 42))
                }
            )
            addView(
                TextView(context).apply {
                    text = app.label
                    textSize = 10f
                    setTextColor(Color.parseColor("#E5E5EA"))
                    gravity = Gravity.CENTER
                    maxLines = 1
                }
            )
            setOnClickListener { launchPackage(app.packageName) }
        }
    }

    private fun actionTile(context: Context, tile: ActionTile): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2C2C2E"))
                cornerRadius = dp(context, 16).toFloat()
            }
            setPadding(dp(context, 6), dp(context, 12), dp(context, 6), dp(context, 10))
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4))
            }
            addView(
                TextView(context).apply {
                    text = tile.glyph
                    textSize = 18f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                }
            )
            addView(
                TextView(context).apply {
                    text = tile.label
                    textSize = 10f
                    setTextColor(Color.parseColor("#E5E5EA"))
                    gravity = Gravity.CENTER
                    maxLines = 2
                }
            )
            setOnClickListener { tile.onTap() }
        }
    }

    private fun tabChip(context: Context, label: String, selected: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(if (selected) Color.WHITE else Color.parseColor("#C7C7CC"))
            background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor("#FF3A3A3C") else Color.TRANSPARENT)
                cornerRadius = dp(context, 18).toFloat()
            }
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun smallButton(context: Context, label: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF3A3A3C"))
                cornerRadius = dp(context, 14).toFloat()
            }
            setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(context, 8)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun sectionLabel(context: Context, text: String): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = 11f
            setTextColor(Color.parseColor("#8A8A8E"))
            setPadding(dp(context, 4), dp(context, 10), 0, dp(context, 6))
        }
    }

    private fun hideDrawer() {
        val wm = windowManager ?: return
        drawerView?.let { view -> runCatching { wm.removeView(view) } }
        drawerView = null
        editingNoteId = null
    }

    private fun hidePie() {
        val wm = windowManager ?: return
        pieView?.let { view -> runCatching { wm.removeView(view) } }
        pieView = null
    }

    private fun hideFollowUp() {
        val wm = windowManager ?: return
        followUpView?.let { view -> runCatching { wm.removeView(view) } }
        followUpView = null
    }

    private fun hidePicker() {
        val wm = windowManager ?: return
        pickerView?.let { view -> runCatching { wm.removeView(view) } }
        pickerView = null
    }

    private fun hidePanels() {
        hideDrawer()
        hidePie()
        hideFollowUp()
        hidePicker()
    }

    private fun showPie() {
        val wm = windowManager ?: return
        val context = appContext ?: return
        if (pieView != null) return
        hideDrawer()
        hideFollowUp()
        hidePicker()

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#66000000"))
            setOnClickListener { hidePie() }
        }

        val size = dp(context, 220)
        val pie = FrameLayout(context).apply { setOnClickListener { } }
        val slices = listOf(
            ActionTile("B", "Boards") { launchPackage("com.aistudio.boards.kxmrvq") },
            ActionTile("K", "Keith") { launchPackage("com.keith.app") },
            ActionTile("N", "Notes") { launchPackage("com.samsung.android.app.notes") },
            ActionTile("C", "Cadence") { launchPackage("com.aistudio.cadence.mxbqkp") },
            ActionTile("D", "Drawer") { hidePie(); showDrawer() },
            ActionTile("F", "Follow") { hidePie(); showFollowUp() }
        )
        val radius = dp(context, 78)
        val sliceSize = dp(context, 52)
        slices.forEachIndexed { index, tile ->
            val angle = Math.toRadians((-90.0 + index * 60.0))
            val cx = (size / 2 + radius * Math.cos(angle) - sliceSize / 2).toInt()
            val cy = (size / 2 + radius * Math.sin(angle) - sliceSize / 2).toInt()
            pie.addView(
                pieSlice(context, tile),
                FrameLayout.LayoutParams(sliceSize, sliceSize).apply {
                    leftMargin = cx
                    topMargin = cy
                }
            )
        }
        pie.addView(
            TextView(context).apply {
                text = "K"
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#121417"))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FF8EB4FF"))
                }
                setOnClickListener { hidePie(); showDrawer() }
            },
            FrameLayout.LayoutParams(dp(context, 48), dp(context, 48)).apply {
                leftMargin = (size - dp(context, 48)) / 2
                topMargin = (size - dp(context, 48)) / 2
            }
        )

        root.addView(
            pie,
            FrameLayout.LayoutParams(size, size).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                marginStart = dp(context, 18)
            }
        )
        wm.addView(
            root,
            overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Gravity.TOP or Gravity.START
            )
        )
        pieView = root
    }

    private fun pieSlice(context: Context, tile: ActionTile): View {
        return TextView(context).apply {
            text = tile.label
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F21C1C1E"))
                setStroke(dp(context, 1), Color.parseColor("#8EB4FF"))
            }
            setOnClickListener { tile.onTap() }
        }
    }

    private fun showFollowUp() {
        val wm = windowManager ?: return
        val context = appContext ?: return
        if (followUpView != null) return
        hideDrawer()
        hidePie()
        hidePicker()

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#66000000"))
            setOnClickListener { hideFollowUp() }
        }
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F21C1C1E"))
                cornerRadius = dp(context, 28).toFloat()
            }
            setOnClickListener { }
        }
        panel.addView(
            TextView(context).apply {
                text = "Follow-up"
                textSize = 22f
                setTextColor(Color.WHITE)
                setPadding(0, 0, 0, dp(context, 10))
            }
        )
        listOf(
            ActionTile("☰", "Paste last clip") {
                val text = DrawerActions.pasteText(context)
                hideFollowUp()
                DrawerActions.toast(context, if (text.isNullOrBlank()) "Clipboard empty" else "Clip ready")
            },
            ActionTile("✎", "Notes") {
                selectedTab = Tab.NOTES
                hideFollowUp()
                showDrawer()
            },
            ActionTile("▣", "Screenshot") {
                hideFollowUp()
                DrawerActions.screenshot(context) {}
            },
            ActionTile("B", "Back") {
                hideFollowUp()
                DrawerActions.back()
            },
            ActionTile("H", "Home") {
                hideFollowUp()
                DrawerActions.home()
            },
            ActionTile("D", "Main drawer") { hideFollowUp(); showDrawer() },
            ActionTile("P", "Pie") { hideFollowUp(); showPie() }
        ).forEach { tile ->
            panel.addView(followUpRow(context, tile))
        }

        val metrics = context.resources.displayMetrics
        root.addView(
            panel,
            FrameLayout.LayoutParams(
                (metrics.widthPixels * 0.82f).toInt(),
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                marginStart = dp(context, 12)
            }
        )
        wm.addView(
            root,
            overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Gravity.TOP or Gravity.START
            )
        )
        followUpView = root
    }

    private fun followUpRow(context: Context, tile: ActionTile): View {
        return TextView(context).apply {
            text = tile.label
            textSize = 15f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2C2C2E"))
                cornerRadius = dp(context, 14).toFloat()
            }
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 8) }
            setOnClickListener { tile.onTap() }
        }
    }

    private fun showTextPicker() {
        val context = appContext ?: return
        val wm = windowManager ?: return
        hidePanels()
        val hits = DrawerAccessibilityService.instance?.collectScreenText().orEmpty()
        if (hits.isEmpty()) {
            DrawerActions.toast(context, "No on-screen text found")
            return
        }
        var selected = hits.first().text
        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#33000000"))
        }
        hits.take(40).forEach { hit ->
            root.addView(
                View(context).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#338EB4FF"))
                        setStroke(dp(context, 1), Color.parseColor("#FF8EB4FF"))
                    }
                    setOnClickListener {
                        selected = hit.text
                        DrawerActions.copyText(context, hit.text)
                        DrawerActions.toast(context, "Copied")
                    }
                },
                FrameLayout.LayoutParams(hit.bounds.width(), hit.bounds.height()).apply {
                    leftMargin = hit.bounds.left
                    topMargin = hit.bounds.top
                }
            )
        }
        val rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F21C1C1E"))
                cornerRadius = dp(context, 20).toFloat()
            }
            setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8))
        }
        listOf(
            "Copy" to { DrawerActions.copyText(context, selected); DrawerActions.toast(context, "Copied") },
            "Search" to { hidePicker(); DrawerActions.searchText(context, selected) },
            "Translate" to { hidePicker(); DrawerActions.translateText(context, selected) },
            "Share" to { hidePicker(); DrawerActions.shareText(context, selected) },
            "All" to {
                selected = hits.joinToString("\n") { it.text }
                DrawerActions.copyText(context, selected)
                DrawerActions.toast(context, "Copied all")
            },
            "Close" to { hidePicker() }
        ).forEach { (label, tap) ->
            rail.addView(followUpRow(context, ActionTile("", label, tap)))
        }
        root.addView(
            rail,
            FrameLayout.LayoutParams(dp(context, 120), FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                marginEnd = dp(context, 12)
            }
        )
        root.addView(
            TextView(context).apply {
                text = "Tap or drag over text"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#CC1C1C1E"))
                    cornerRadius = dp(context, 18).toFloat()
                }
                setPadding(dp(context, 16), dp(context, 10), dp(context, 16), dp(context, 10))
            },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(context, 36)
            }
        )
        wm.addView(
            root,
            overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Gravity.TOP or Gravity.START
            )
        )
        pickerView = root
    }

    private fun showColorPicker() {
        val context = appContext ?: return
        DrawerActions.captureForPicker { bitmap ->
            if (bitmap == null) {
                DrawerActions.toast(context, "Color picker needs a screenshot")
                return@captureForPicker
            }
            showColorPicker(bitmap)
        }
    }

    private fun showColorPicker(bitmap: Bitmap) {
        val context = appContext ?: return
        val wm = windowManager ?: return
        hidePanels()
        val root = FrameLayout(context)
        val image = ImageView(context).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
        }
        root.addView(
            image,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val readout = TextView(context).apply {
            text = "Tap a color"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1C1C1E"))
                cornerRadius = dp(context, 18).toFloat()
            }
            setPadding(dp(context, 16), dp(context, 10), dp(context, 16), dp(context, 10))
        }
        root.addView(
            readout,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(context, 36)
            }
        )
        image.setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_MOVE) {
                val x = ((event.x / view.width) * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                val y = ((event.y / view.height) * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
                val color = bitmap.getPixel(x, y)
                val hex = String.format("#%06X", 0xFFFFFF and color)
                readout.text = hex
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    DrawerActions.copyText(context, hex)
                    DrawerActions.toast(context, "$hex copied")
                    hidePicker()
                }
            }
            true
        }
        wm.addView(
            root,
            overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Gravity.TOP or Gravity.START
            )
        )
        pickerView = root
    }

    private fun launchPackage(packageName: String) {
        val context = appContext ?: return
        DrawerActions.launchPackage(context, packageName)
        hidePanels()
    }

    private fun iconFor(context: Context, packageName: String) = try {
        context.packageManager.getApplicationIcon(packageName)
    } catch (_: Exception) {
        context.packageManager.defaultActivityIcon
    }

    private fun recentApps(context: Context): List<LaunchApp> {
        val defaults = listOf(
            "com.aistudio.boards.kxmrvq",
            "com.keith.app",
            "com.samsung.android.app.notes",
            "com.android.settings"
        )
        val packages = (RecentsStore.list(context) + defaults)
            .distinct()
            .filter { it == "com.keith.app" || DrawerActions.canLaunch(context, it) }
            .take(4)
        return packages.map { pkg ->
            LaunchApp(
                if (pkg == "com.keith.app") "Keith" else DrawerActions.appLabel(context, pkg),
                pkg
            )
        }
    }

    private fun actionTiles(context: Context): List<ActionTile> = listOf(
        ActionTile("▣", "AI Select") {
            hidePanels()
            DrawerActions.openAiSelect(context)
        },
        ActionTile("✂", "Screenshot") {
            hidePanels()
            DrawerActions.screenshot(context) {}
        },
        ActionTile("●", "Recorder") {
            hidePanels()
            DrawerActions.openScreenRecorder(context)
        },
        ActionTile("T", "Text Pick") {
            hidePanels()
            mainHandler.postDelayed({ showTextPicker() }, 180)
        },
        ActionTile("⊘", "Force Stop") {
            hidePanels()
            DrawerActions.openCurrentAppInfo(context)
        },
        ActionTile("↻", "Restart") {
            hidePanels()
            DrawerActions.restartCurrentApp(context)
        },
        ActionTile("⟳", "Rotate") { DrawerActions.toggleAutoRotate(context) },
        ActionTile("♪", "Song Search") {
            hidePanels()
            DrawerActions.openSongSearch(context)
        },
        ActionTile("◉", "Color") {
            hidePanels()
            mainHandler.postDelayed({ showColorPicker() }, 180)
        },
        ActionTile("◎", "Lens") {
            hidePanels()
            DrawerActions.openLens(context)
        },
        ActionTile("▦", "QR") {
            hidePanels()
            DrawerActions.openLens(context)
        },
        ActionTile("K", "Keith") { launchPackage("com.keith.app") }
    )

    private fun overlayParams(
        width: Int,
        height: Int,
        gravity: Int,
        focusable: Boolean = false
    ): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            if (focusable) {
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }
        }
    }

    private fun dp(context: Context, value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }

    private enum class Tab { ACTIONS, CLIPBOARD, NOTES }

    private data class LaunchApp(val label: String, val packageName: String)

    private data class ActionTile(val glyph: String, val label: String, val onTap: () -> Unit)

    private class EdgePullListener : View.OnTouchListener {
        private var startX = 0f
        private var downAt = 0L
        private var opened = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    downAt = System.currentTimeMillis()
                    opened = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!opened && event.rawX - startX > 56f) {
                        opened = true
                        openDrawer()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val held = System.currentTimeMillis() - downAt
                    if (!opened && held >= 420L && event.rawX - startX < 28f) {
                        openPie()
                    } else if (!opened && event.rawX - startX > 36f) {
                        openDrawer()
                    }
                }
            }
            return true
        }
    }
}
