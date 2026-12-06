package com.taynotfound.abyssal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.taynotfound.abyssal.core.tr

/**
 * Das volle Update-Pop-up: verdunkelt den Bildschirm, zeigt Version und Neuerungen und
 * bietet „Herunterladen“ (öffnet die APK auf GitHub) und „Später“ an.
 */
class UpdatePopup(
    context: Context,
    private val release: Updater.Release,
    installed: Int,
    onDownload: () -> Unit,
    onLater: () -> Unit,
) : FrameLayout(context) {

    init {
        setBackgroundColor(Color.argb(205, 6, 4, 2))
        isClickable = true
        setOnClickListener { onLater() }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.panelBg(context, 14f, Pal.PANEL, Pal.PANEL2, Pal.GOLD, 1.6f)
            setPadding(context.dp(18f), context.dp(16f), context.dp(18f), context.dp(14f))
            isClickable = true
            setOnClickListener { }
        }

        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Badge(context), LinearLayout.LayoutParams(context.dp(56f), context.dp(56f)).apply { rightMargin = context.dp(12f) })
        val titles = Ui.column(context)
        titles.addView(Ui.text(context, tr("Update verfügbar", "Update available"), 19f, Pal.GOLD, bold = true, serif = true))
        titles.addView(Ui.text(
            context,
            tr("Neu: Build ${release.versionCode - 100} · Du hast ${installed - 100}", "New: build ${release.versionCode - 100} · you have ${installed - 100}"),
            12.5f, Pal.DIM,
        ).apply { setPadding(0, context.dp(3f), 0, 0) })
        head.addView(titles, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(head)

        val scroll = CappedScroll(context, context.dp(180f))
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(Ui.text(
            context,
            release.notes.ifBlank { tr("Ein neuer Build ist da.", "A new build is out.") },
            13f, Pal.TEXT,
        ).apply { setPadding(context.dp(2f), context.dp(10f), context.dp(2f), context.dp(6f)) })
        card.addView(scroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(10f) })

        card.addView(Ui.text(
            context,
            tr(
                "Die APK liegt auf GitHub. Zum Installieren musst du „Unbekannte Quellen“ für den Browser erlauben.",
                "The APK is on GitHub. To install it, allow unknown sources for your browser.",
            ),
            11.5f, Pal.MUTED,
        ))

        val buttons = Ui.row(context, spacingDp = 8f)
        buttons.addView(
            Ui.button(context, tr("Herunterladen", "Download"), primary = true) { onDownload() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        buttons.addView(
            Ui.button(context, tr("Später", "Later"), primary = false) { onLater() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        card.addView(buttons, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(12f) })

        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            leftMargin = context.dp(20f); rightMargin = context.dp(20f)
        })
    }

    /** Scrollbereich für die Neuerungen: so hoch wie der Text, höchstens [maxH]. */
    private class CappedScroll(ctx: Context, private val maxH: Int) : ScrollView(ctx) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
        }
    }

    /** Das Gerätesymbol mit goldenem Schein über dem Titel. */
    private class Badge(ctx: Context) : View(ctx) {
        override fun onDraw(c: Canvas) {
            Px.halo(c, width / 2f, height / 2f, width * 0.5f, Renderer.withAlpha(Pal.GOLD, 60))
            Icons.draw(c, Icon.TABLET, width / 2f, height / 2f, width * 0.66f, Pal.GOLD)
        }
    }
}
