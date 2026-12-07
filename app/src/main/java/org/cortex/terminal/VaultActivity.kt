package org.cortex.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import org.cortex.terminal.emulator.TerminalColor
import org.cortex.terminal.view.Chrome
import org.cortex.terminal.view.showInChrome

/**
 * Settings' "Keys & Passwords" screen: the vault of [VaultStore] as a list — every user,
 * service and key of the environment in one place, to see, copy, change and add to.
 * Drawn in the app's own chrome (the terminal colour scheme, its cards and buttons), the
 * way the desktop screen and the dialogs are, so it reads as part of this app.
 */
class VaultActivity : AppCompatActivity() {

    private lateinit var listBox: LinearLayout
    private var entries: MutableList<VaultStore.Entry> = mutableListOf()
    private lateinit var p: Chrome.Palette

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.vault_title)
        // The app's own colours: the chosen terminal scheme, applied the way the desktop
        // screen applies it
        val themeKey = PreferenceManager.getDefaultSharedPreferences(this)
            .getString("terminal_theme", "amoled") ?: "amoled"
        TerminalColor.applyTheme(themeKey)
        Chrome.apply(TerminalColor.SCHEMES.getValue(TerminalColor.currentThemeId))
        p = Chrome.palette

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(10), dp(12), dp(4))
        }
        bar.addView(Button(this).apply {
            text = getString(R.string.vault_collect)
            setTextColor(p.text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            background = Chrome.buttonBackground(p, dp(18).toFloat(), dp(1), filled = false)
            setOnClickListener { collect() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        bar.addView(Button(this).apply {
            text = getString(R.string.vault_add)
            setTextColor(p.onAccent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            background = Chrome.buttonBackground(p, dp(18).toFloat(), dp(1), filled = true)
            setOnClickListener { edit(null) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(bar)
        root.addView(TextView(this).apply {
            text = getString(R.string.vault_hint)
            setTextColor(p.textDim)
            setPadding(dp(16), dp(6), dp(16), dp(8))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, dp(10), dp(16))
        }
        root.addView(ScrollView(this).apply { addView(listBox) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        // The top of the screen in the app's colours, painted the way SettingsActivity
        // paints its own: the static theme of the manifest is a dark one, so without this
        // the action bar stayed black whatever scheme was chosen, while the settings
        // screen's bar follows the scheme. Bar, title, back arrow and system bars all
        // take the palette here.
        window.setBackgroundDrawable(ColorDrawable(p.bg))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setBackgroundDrawable(ColorDrawable(p.bar))
        supportActionBar?.title = SpannableString(getString(R.string.vault_title)).apply {
            setSpan(ForegroundColorSpan(p.text), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        AppCompatResources.getDrawable(this, R.drawable.ic_arrow_back)?.let {
            supportActionBar?.setHomeAsUpIndicator(it.mutate().apply { setTint(p.text) })
        }
        window.statusBarColor = p.bar
        window.navigationBarColor = p.bar
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !p.dark
        controller.isAppearanceLightNavigationBars = !p.dark

        entries = VaultStore.load(this)
        render()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun render() {
        listBox.removeAllViews()
        for (kind in VaultStore.Kind.values()) {
            val group = entries.filter { it.kind == kind }
            if (group.isEmpty()) continue
            listBox.addView(TextView(this).apply {
                text = getString(kindTitle(kind))
                setTextColor(p.textDim)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(6), dp(16), dp(6), dp(6))
                setTypeface(typeface, Typeface.BOLD)
            })
            for (e in group) {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = Chrome.keyBackground(p, dp(14).toFloat(), dp(1))
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    isClickable = true
                    setOnClickListener { show(e) }
                }
                card.addView(TextView(this).apply {
                    text = e.title
                    setTextColor(p.text)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                })
                val sub = StringBuilder()
                if (e.username.isNotBlank()) sub.append(e.username)
                if (e.details.isNotBlank()) {
                    if (sub.isNotEmpty()) sub.append(" · ")
                    sub.append(e.details.lineSequence().first())
                }
                if (e.secret.isBlank()) {
                    if (sub.isNotEmpty()) sub.append("  —  ")
                    sub.append(getString(R.string.vault_not_saved))
                }
                if (sub.isNotEmpty()) {
                    card.addView(TextView(this).apply {
                        text = sub.toString()
                        setTextColor(p.textDim)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        setPadding(0, dp(2), 0, 0)
                    })
                }
                listBox.addView(card, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) })
            }
        }
    }

    private fun kindTitle(kind: VaultStore.Kind) = when (kind) {
        VaultStore.Kind.USER -> R.string.vault_kind_user
        VaultStore.Kind.SERVICE -> R.string.vault_kind_service
        VaultStore.Kind.KEY -> R.string.vault_kind_key
        VaultStore.Kind.NOTE -> R.string.vault_kind_note
    }

    private fun show(e: VaultStore.Entry) {
        val shown = if (e.secret.isBlank()) getString(R.string.vault_not_saved) else "••••••••"
        val body = StringBuilder()
        if (e.username.isNotBlank()) body.append(getString(R.string.vault_field_user)).append(": ").append(e.username).append("\n")
        body.append(getString(R.string.vault_field_secret)).append(": ").append(shown)
        if (e.details.isNotBlank()) body.append("\n").append(e.details)
        val dialog = AlertDialog.Builder(this)
            .setTitle(e.title)
            .setMessage(body.toString())
            .setNegativeButton(R.string.vault_close, null)
            .setNeutralButton(R.string.vault_edit) { _, _ -> edit(e) }
        if (e.secret.isNotBlank()) {
            dialog.setPositiveButton(R.string.vault_show_copy) { _, _ ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(e.title, e.secret))
                Toast.makeText(this, getString(R.string.vault_copied), Toast.LENGTH_SHORT).show()
            }
        }
        dialog.showInChrome()
    }

    private fun edit(e: VaultStore.Entry?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val kinds = VaultStore.Kind.values()
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@VaultActivity, android.R.layout.simple_spinner_dropdown_item,
                kinds.map { getString(kindTitle(it)) })
            setSelection(kinds.indexOf(e?.kind ?: VaultStore.Kind.NOTE))
        }
        if (e == null) box.addView(spinner)
        fun field(hintRes: Int, value: String, multiLine: Boolean = false) = EditText(this).apply {
            hint = getString(hintRes)
            setText(value)
            setTextColor(p.text)
            setHintTextColor(p.textFaint)
            if (multiLine) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val titleIn = field(R.string.vault_field_title, e?.title ?: "")
        val userIn = field(R.string.vault_field_user, e?.username ?: "")
        val secretIn = field(R.string.vault_field_secret, e?.secret ?: "", multiLine = true)
        val detailsIn = field(R.string.vault_field_details, e?.details ?: "", multiLine = true)
        box.addView(titleIn); box.addView(userIn); box.addView(secretIn); box.addView(detailsIn)

        val builder = AlertDialog.Builder(this)
            .setTitle(if (e == null) R.string.vault_add else R.string.vault_edit)
            .setView(box)
            .setNegativeButton(R.string.vault_close, null)
            .setPositiveButton(R.string.vault_save) { _, _ ->
                val entry = e ?: VaultStore.Entry(
                    VaultStore.newId(), kinds[spinner.selectedItemPosition], "", "", "", "", 0
                )
                entry.title = titleIn.text.toString().ifBlank { entry.username }
                entry.username = userIn.text.toString()
                entry.secret = secretIn.text.toString()
                entry.details = detailsIn.text.toString()
                entry.updatedAt = System.currentTimeMillis()
                if (e == null) entries += entry
                VaultStore.save(this, entries)
                render()
                // A user's password saved here is the system's too
                if (entry.kind == VaultStore.Kind.USER && entry.secret.isNotBlank()) {
                    val app = applicationContext
                    Thread({
                        val err = VaultStore.applyUserPassword(app, entry.username, entry.secret)
                        runOnUiThread {
                            Toast.makeText(this,
                                if (err == null) getString(R.string.vault_applied)
                                else getString(R.string.vault_apply_failed, err),
                                Toast.LENGTH_LONG).show()
                        }
                    }, "Cortex-VaultApply").start()
                }
            }
        if (e != null) {
            builder.setNeutralButton(R.string.vault_delete) { _, _ ->
                entries.remove(e)
                VaultStore.save(this, entries)
                render()
            }
        }
        builder.showInChrome()
    }

    private fun collect() {
        val n = VaultStore.collectKeys(this, entries)
        VaultStore.save(this, entries)
        render()
        Toast.makeText(this, getString(R.string.vault_collected, n), Toast.LENGTH_SHORT).show()
    }
}
