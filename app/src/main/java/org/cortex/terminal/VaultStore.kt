package org.cortex.terminal

import android.content.Context
import org.cortex.terminal.desktop.DesktopAddon
import org.cortex.terminal.runtime.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The vault of Settings' "Keys & Passwords": every password and key of the environment in one
 * place — the Linux users' passwords, the services' credentials, and the key files — kept in a
 * JSON file of the app's own private storage (never in the rootfs, never synced anywhere).
 *
 * A user's password saved here is also applied to the system (chpasswd), so from then on this
 * is where it lives: the system itself keeps only a hash, which is why an existing password
 * cannot be read back into the vault — it is entered (or changed) here once.
 */
object VaultStore {

    enum class Kind { USER, SERVICE, KEY, NOTE }

    data class Entry(
        val id: String,
        var kind: Kind,
        var title: String,
        var username: String,
        var secret: String,
        var details: String,
        var updatedAt: Long
    )

    private fun file(context: Context) = File(context.filesDir, "vault.json")

    fun load(context: Context): MutableList<Entry> {
        val f = file(context)
        if (!f.exists()) return seed(context)
        return try {
            val arr = JSONArray(f.readText())
            val out = mutableListOf<Entry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out += Entry(
                    o.getString("id"),
                    runCatching { Kind.valueOf(o.getString("kind")) }.getOrDefault(Kind.NOTE),
                    o.optString("title"), o.optString("username"), o.optString("secret"),
                    o.optString("details"), o.optLong("updatedAt")
                )
            }
            // The first seed also listed system accounts that can never log in (nobody);
            // they are not users of anyone's vault
            out.removeAll { it.kind == Kind.USER && (it.username == "nobody" || it.username == "nogroup") }
            out
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun save(context: Context, entries: List<Entry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(JSONObject().apply {
                put("id", e.id); put("kind", e.kind.name); put("title", e.title)
                put("username", e.username); put("secret", e.secret)
                put("details", e.details); put("updatedAt", e.updatedAt)
            })
        }
        file(context).writeText(arr.toString())
    }

    fun newId(): String = "e" + System.currentTimeMillis().toString(36) + (0..999).random()

    /** First open: the users of the system, its services, and the key files read from the rootfs. */
    private fun seed(context: Context): MutableList<Entry> {
        val out = mutableListOf<Entry>()
        val now = System.currentTimeMillis()
        val root = Environment.getCortexRoot(context)
        val home = Environment.getHomeDir(context)

        // The login users (their passwords are empty here until saved once — see the class doc)
        try {
            for (line in File(root, "etc/passwd").readLines()) {
                val p = line.split(":")
                if (p.size < 7) continue
                val uid = p[2].toIntOrNull() ?: continue
                // Real login users only: system accounts (nobody and friends) have a nologin
                // or false shell and a five-digit uid, and can never hold a password to save
                val loginShell = !p[6].endsWith("nologin") && !p[6].endsWith("false")
                if (((uid >= 1000 && uid < 60000) || p[0] == "root") && loginShell) {
                    out += Entry(newId(), Kind.USER, "Linux user", p[0], "", "uid $uid, shell ${p[6]}", now)
                }
            }
        } catch (e: Exception) { }

        // The services that hold credentials or keys
        out += Entry(newId(), Kind.SERVICE, "SSH server", "", "", "OpenSSH on port 8022 (cortex-sshd)", now)
        out += Entry(newId(), Kind.SERVICE, "Tailscale", "cortex-s26", "", "Node 100.89.194.47; its key is the Tailscale state entry", now)
        out += Entry(newId(), Kind.SERVICE, "Antigravity", "", "", "Google sign-in of the Antigravity app; its token is the Antigravity OAuth token entry", now)

        collectKeys(context, out, now)
        save(context, out)
        return out
    }

    /** (Re)reads the key material from the rootfs into new KEY entries; returns how many were added. */
    fun collectKeys(context: Context, entries: MutableList<Entry>, now: Long = System.currentTimeMillis()): Int {
        val root = Environment.getCortexRoot(context)
        val home = Environment.getHomeDir(context)
        var added = 0
        fun addFile(title: String, f: File, details: String) {
            try {
                if (f.exists() && f.isFile && f.length() in 1..65536) {
                    entries += Entry(newId(), Kind.KEY, title, "", f.readText().trim(), details, now)
                    added++
                }
            } catch (e: Exception) { }
        }
        for (name in listOf("ssh_host_ed25519_key", "ssh_host_ecdsa_key", "ssh_host_rsa_key")) {
            addFile("SSH host key ($name)", File(root, "etc/ssh/$name"), "The SSH server's private host key")
        }
        addFile("SSH authorized keys", File(home, ".ssh/authorized_keys"), "Public keys allowed to sign in over SSH")
        addFile("Tailscale state", File(root, "var/lib/tailscale/tailscaled.state"), "The Tailscale node's state, with its machine key")
        addFile("Antigravity OAuth token", File(home, ".gemini/jetski-standalone-oauth-token"), "The token Antigravity signs in to Google with")
        return added
    }

    /** Applies a user's password to the system; null on success, else what went wrong. */
    fun applyUserPassword(context: Context, username: String, password: String): String? {
        if (!username.matches(Regex("[A-Za-z0-9._-]+"))) return "bad user name"
        val esc = password.replace("'", "'\\''")
        val line = "$username:$esc"
        val result = DesktopAddon.run(context, "printf '%s' '$line' | sudo chpasswd", 60_000)
        return if (result.exitCode == 0) null else result.output.ifBlank { "exit ${result.exitCode}" }
    }
}
