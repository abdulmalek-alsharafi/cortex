package org.cortex.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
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

/**
 * Settings' "Keys & Passwords" screen: the vault of [VaultStore] as a list — every user,
 * service and key of the environment in one place, to see, copy, change and add to.
 */
class VaultActivity : AppCompatActivity() {

    private lateinit var listBox: LinearLayout
    private var entries: MutableList<VaultStore.Entry> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.vault_title)
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        bar.addView(Button(this).apply {
            text = getString(R.string.vault_collect)
            setOnClickListener { collect() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(Button(this).apply {
            text = getString(R.string.vault_add)
            setOnClickListener { edit(null) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(bar)
        root.addView(TextView(this).apply {
            text = getString(R.string.vault_hint)
            setPadding(dp(16), 0, dp(16), dp(8))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), dp(16))
        }
        root.addView(ScrollView(this).apply { addView(listBox) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        entries = VaultStore.load(this)
        render()
    }

    private fun render() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        listBox.removeAllViews()
        for (kind in VaultStore.Kind.values()) {
            val group = entries.filter { it.kind == kind }
            if (group.isEmpty()) continue
            listBox.addView(TextView(this).apply {
                text = getString(kindTitle(kind))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(8), dp(14), dp(8), dp(4))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            for (e in group) {
                listBox.addView(TextView(this).apply {
                    val sub = listOf(e.title, e.username).filter { it.isNotBlank() }.joinToString(" · ")
                    text = (if (e.secret.isBlank()) sub + "  —  " + getString(R.string.vault_not_saved) else sub)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    setOnClickListener { show(e) }
                })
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
        dialog.show()
    }

    private fun edit(e: VaultStore.Entry?) {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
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
        val titleIn = EditText(this).apply { hint = getString(R.string.vault_field_title); setText(e?.title ?: "") }
        val userIn = EditText(this).apply { hint = getString(R.string.vault_field_user); setText(e?.username ?: "") }
        val secretIn = EditText(this).apply {
            hint = getString(R.string.vault_field_secret)
            setText(e?.secret ?: "")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val detailsIn = EditText(this).apply {
            hint = getString(R.string.vault_field_details)
            setText(e?.details ?: "")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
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
        builder.show()
    }

    private fun collect() {
        val n = VaultStore.collectKeys(this, entries)
        VaultStore.save(this, entries)
        render()
        Toast.makeText(this, getString(R.string.vault_collected, n), Toast.LENGTH_SHORT).show()
    }
}
