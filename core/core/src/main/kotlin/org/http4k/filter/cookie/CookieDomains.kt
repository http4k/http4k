package org.http4k.filter.cookie

import org.http4k.core.cookie.Cookie
import java.io.File
import java.io.Reader

/**
 * Decides how far a `Set-Cookie` `Domain` may widen a cookie: returns the cookie to store,
 * the cookie without its `Domain` to make it host-only, or null to drop it.
 */
fun interface CookieDomains {
    fun scope(cookie: Cookie, originHost: String): Cookie?

    companion object {
        /**
         * Ignores the `Domain` attribute: every cookie goes back only to the host that set it.
         */
        val HostOnly = CookieDomains { cookie, _ -> cookie.copy(domain = null) }

        /**
         * RFC 6265 §5.3: a `Domain` that the lookup says is a public suffix is dropped, unless it equals the host.
         */
        fun PublicSuffixes(isPublicSuffix: (String) -> Boolean) = CookieDomains { cookie, originHost ->
            val domain = cookie.domain?.removePrefix(".")?.lowercase()
            when {
                domain.isNullOrBlank() || !isPublicSuffix(domain) -> cookie
                domain == originHost -> cookie.copy(domain = null)
                else -> null
            }
        }

        /**
         * RFC 6265 §5.3 using the rules of a Public Suffix List file
         */
        fun PublicSuffixes(publicSuffixList: Reader) = PublicSuffixes(PublicSuffixList(publicSuffixList))

        /**
         * RFC 6265 §5.3 using a Public Suffix List file, such as `public_suffix_list.dat`
         */
        fun PublicSuffixes(publicSuffixList: File) = PublicSuffixes(publicSuffixList.reader())

        /**
         * Treats only dotless names (e.g. `com`) as public suffixes, so a host can plant cookies under `co.uk`.
         *
         * Do NOT use in production!
         */
        val Insecure = PublicSuffixes { !it.contains(".") }
    }
}
