package com.storescore.app.export

import android.content.Context
import android.content.res.Configuration
import com.storescore.app.R
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.session.CertificateContent
import java.util.Locale

object CertificateDesign {
    /** Both languages can be made whatever the phone is set to. */
    fun pages(context: Context, content: CertificateContent, hebrew: Boolean, cover: CoverKey?): CertificatePages {
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(if (hebrew) "iw" else "en")) }
        val words = context.createConfigurationContext(config)
        return CertificatePages(
            context, content.text(hebrew), cover,
            CertificatePages.Labels(words.getString(R.string.pb_cert_contents)) { page, of -> words.getString(R.string.pb_cert_page, page, of) },
        )
    }
}
