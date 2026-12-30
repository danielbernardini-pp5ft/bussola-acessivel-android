package br.org.bussolaacessivel.updates

/**
 * Versão de aplicativo no formato semântico simplificado: MAJOR.MINOR.PATCH[-PRERELEASE][+BUILD].
 * Aceita também prefixo "v" (usado em tags do GitHub) e versões parciais como "1.2".
 */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        // Versão final é mais nova que qualquer pré-versão da mesma versão.
        if (preRelease == null && other.preRelease == null) return 0
        if (preRelease == null) return 1
        if (other.preRelease == null) return -1
        return comparePreRelease(preRelease, other.preRelease)
    }

    override fun toString(): String =
        buildString {
            append("$major.$minor.$patch")
            if (preRelease != null) append("-$preRelease")
        }

    companion object {
        private val PATTERN = Regex(
            "^(?:[vV])?(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$"
        )

        fun parse(raw: String?): AppVersion? {
            val text = raw?.trim() ?: return null
            if (text.isEmpty()) return null
            val match = PATTERN.matchEntire(text) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotEmpty() }
            return AppVersion(major, minor, patch, pre)
        }

        /** Retorna true somente quando `available` é uma versão válida e mais nova que `installed`. */
        fun isNewer(available: String?, installed: String?): Boolean {
            val a = parse(available) ?: return false
            val i = parse(installed) ?: return false
            return a > i
        }

        private fun comparePreRelease(a: String, b: String): Int {
            val pa = a.split('.')
            val pb = b.split('.')
            val size = minOf(pa.size, pb.size)
            for (i in 0 until size) {
                val x = pa[i]
                val y = pb[i]
                val xn = x.toIntOrNull()
                val yn = y.toIntOrNull()
                val cmp = when {
                    xn != null && yn != null -> xn.compareTo(yn)
                    xn != null -> -1 // identificador numérico tem precedência sobre alfanumérico
                    yn != null -> 1
                    else -> x.compareTo(y)
                }
                if (cmp != 0) return cmp
            }
            return pa.size.compareTo(pb.size)
        }
    }
}
