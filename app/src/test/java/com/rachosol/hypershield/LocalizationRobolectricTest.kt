package com.rachosol.hypershield

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalizationRobolectricTest {

  private val supportedLocales =
    listOf(
      Locale.forLanguageTag("es"),
      Locale.forLanguageTag("en"),
      Locale.forLanguageTag("pt"),
      Locale.forLanguageTag("fr"),
      Locale.forLanguageTag("de"),
      Locale.forLanguageTag("it"),
      Locale.forLanguageTag("zh-CN"),
      Locale.forLanguageTag("ja"),
      Locale.forLanguageTag("ko"),
      Locale.forLanguageTag("ru"),
    )

  @Test
  fun allTenLocalesResolveHyperShieldBrandingAndNavigationStrings() {
    val baseContext = ApplicationProvider.getApplicationContext<Context>()

    for (locale in supportedLocales) {
      val config = Configuration(baseContext.resources.configuration).apply { setLocale(locale) }
      val localizedContext = baseContext.createConfigurationContext(config)

      assertEquals("HyperShield", localizedContext.getString(R.string.app_name))
      assertEquals(
        "github.com/rachosol/HyperShield",
        localizedContext.getString(R.string.credits_github_label),
      )
      assertEquals(
        "https://github.com/rachosol/HyperShield",
        localizedContext.getString(R.string.credits_github_url),
      )

      val keyStrings =
        listOf(
          localizedContext.getString(R.string.nav_filtered),
          localizedContext.getString(R.string.nav_rules),
          localizedContext.getString(R.string.nav_settings),
          localizedContext.getString(R.string.rules_screen_title),
          localizedContext.getString(R.string.settings_screen_title),
          localizedContext.getString(R.string.credits_created_by),
          localizedContext.getString(R.string.credits_open_github_cd),
          localizedContext.getString(R.string.gemini_api_key_guide_title),
          localizedContext.getString(R.string.gemini_api_key_get_free_btn),
          localizedContext.getString(R.string.overlay_title_suspicious),
          localizedContext.getString(R.string.overlay_title_blocked),
          localizedContext.getString(R.string.hyperos_overlay_title),
          localizedContext.getString(R.string.hyperos_overlay_xiaomi_note),
          localizedContext.getString(R.string.rules_block_suspicious_title),
          localizedContext.getString(R.string.stir_badge_passed),
          localizedContext.getString(R.string.stir_badge_failed),
          localizedContext.getString(R.string.verdict_carrier_label, "Publicidad"),
          localizedContext.getString(R.string.sim_stage_carrier_cnap),
          localizedContext.getString(R.string.sim_cnap_placeholder),
          localizedContext.getString(R.string.sim_preset_cnap_ad),
          localizedContext.getString(R.string.sim_preset_cnap_fraud),
          localizedContext.getString(R.string.verdict_wangiri_intl),
          localizedContext.getString(R.string.verdict_ipqs_high_voip, 90),
          localizedContext.getString(R.string.verdict_ipqs_high, 88),
          localizedContext.getString(R.string.verdict_ipqs_voip, 55),
          localizedContext.getString(R.string.verdict_ipqs_caution, 72),
          localizedContext.getString(R.string.verdict_ipqs_safe, 5),
          localizedContext.getString(R.string.sim_stage_cache_30d),
          localizedContext.getString(R.string.sim_stage_ipqs),
          localizedContext.getString(R.string.sms_smishing_local_reason, "4-72"),
          localizedContext.getString(R.string.notif_sms_smishing_title),
          localizedContext.getString(R.string.filtered_tab_sms_alerts),
          localizedContext.getString(R.string.sms_smishing_badge),
          localizedContext.getString(R.string.rules_sms_smishing_section),
          localizedContext.getString(R.string.rules_sms_smishing_title),
          localizedContext.getString(R.string.ipqs_api_key_title),
          localizedContext.getString(R.string.ipqs_cache_30d_badge, 12),
          localizedContext.getString(R.string.ipqs_api_key_guide_title),
          localizedContext.getString(R.string.ipqs_api_key_get_free_btn),
          localizedContext.getString(R.string.ipqs_clear_cache_btn),
        )
      for (value in keyStrings) {
        assertTrue("Blank string in locale $locale", value.isNotBlank())
        assertFalse(
          "Residual HyperPhone string in $locale: $value",
          value.contains("HyperPhone", ignoreCase = true),
        )
        assertFalse(
          "Residual HyperContacts string in $locale: $value",
          value.contains("HyperContacts", ignoreCase = true),
        )
      }
    }
  }
}
