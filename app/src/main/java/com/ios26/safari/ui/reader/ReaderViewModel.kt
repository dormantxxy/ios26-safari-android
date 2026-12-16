package com.ios26.safari.ui.reader

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class ReaderUiState(
    val title: String = "阅读器",
    val isLoading: Boolean = true,
)

/**
 * 阅读器视图状态。
 * 正文提取采用本地注入阅读样式（API_CONTRACT §4 的降级策略：无后端时本地处理），
 * 结构化 ReaderBlock 接口由数据层后续接入，本 ViewModel 预留状态位。
 */
@HiltViewModel
class ReaderViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    fun onTitleChanged(title: String) {
        _uiState.value = _uiState.value.copy(title = title.ifBlank { "阅读器" })
    }

    fun onPageFinished() {
        _uiState.value = _uiState.value.copy(isLoading = false)
    }

    companion object {
        /** 本地阅读模式脚本：隐藏站点框架元素，重排正文为舒适阅读版式。 */
        const val READER_SCRIPT = """
            (function(){
              var style = document.createElement('style');
              style.textContent =
                'html,body{margin:0!important;padding:0!important;background:#fbfbfd!important;}' +
                'header,nav,footer,aside,form,iframe,script,.ad,.ads,.banner,.sidebar,#comments' +
                '{display:none!important;}' +
                'article,main,#content,.post-content{display:block!important;max-width:680px!important;' +
                'margin:0 auto!important;padding:24px 20px 80px!important;}' +
                'body{font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif!important;' +
                'font-size:18px!important;line-height:1.75!important;color:#1c1c1e!important;}' +
                'img{max-width:100%!important;height:auto!important;border-radius:8px;}' +
                'a{color:#0a84ff!important;text-decoration:none;}';
              document.head.appendChild(style);
            })();
        """
    }
}
