package com.meowl.was2up.common.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.LocaleList

/**
 * 글자 입력칸의 키보드 설정. 앱 언어(한국어/English)와 상관없이 기기에 설치된 어떤 키보드 언어로도 칠 수 있게
 * 언어 힌트를 비운다. 앱 언어를 힌트로 넘기면 키보드가 그 언어로 고정되는 기기가 있다.
 */
fun anyLanguageKeyboard(
    imeAction: ImeAction,
    keyboardType: KeyboardType = KeyboardType.Text,
) = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction, hintLocales = LocaleList(emptyList()))
