package com.meowl.was2up.auth.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.meowl.was2up.auth.domain.HomeAddress

// TODO(eunsong): FR-U-02 E4 주소 검색 컴포넌트가 병합되면 이 임시 시트를 그 컴포넌트로 교체
private val SAMPLE_ADDRESSES = listOf(
    HomeAddress(address = "서울 동작구 흑석로 84", lat = 37.5048, lng = 126.9570),
    HomeAddress(address = "서울 마포구 양화로 160", lat = 37.5572, lng = 126.9245),
    HomeAddress(address = "서울 강남구 강남대로 396", lat = 37.4979, lng = 127.0276),
)

/** 주소 검색(E4)이 준비되기 전까지 예시 주소 중에서 고르게 하는 임시 시트. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SampleAddressSheet(
    onSelect: (HomeAddress) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding()) {
            SAMPLE_ADDRESSES.forEach { address ->
                ListItem(modifier = Modifier.clickable { onSelect(address) }) {
                    Text(address.address)
                }
            }
        }
    }
}
