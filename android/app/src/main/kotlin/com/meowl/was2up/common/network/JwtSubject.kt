package com.meowl.was2up.common.network

import java.util.Base64

/** 서버 JWT의 `sub`(사용자 id). 서명은 서버가 검증하므로 앱은 "내가 누구인지"만 읽는다. 읽지 못하면 null. */
fun jwtSubject(token: String): Long? = runCatching {
    val payload = String(Base64.getUrlDecoder().decode(token.split('.')[1]), Charsets.UTF_8)
    Regex(""""sub"\s*:\s*"?(\d+)"?""").find(payload)?.groupValues?.get(1)?.toLong()
}.getOrNull()
