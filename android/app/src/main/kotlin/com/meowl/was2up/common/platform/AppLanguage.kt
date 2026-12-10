package com.meowl.was2up.common.platform

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * 앱 화면 언어. [SYSTEM]이면 기기 설정을 따른다.
 * 선택은 앱 로케일로 저장돼 다음 실행에도 유지되고, 바꾸면 화면이 다시 만들어진다.
 */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    KOREAN("ko"),
    ENGLISH("en"),
    ;

    companion object {
        fun current(): AppLanguage {
            val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            return entries.firstOrNull { it != SYSTEM && tag.startsWith(it.tag) } ?: SYSTEM
        }

        fun apply(language: AppLanguage) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
        }
    }
}
