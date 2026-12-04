package io.github.boulea7.wordspace.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.state.SubRoute
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

/** 一份随包法律文本：[id] 对应 [LegalDocs.DOCS] 与子路由参数，[assetPath] 为 assets 内路径。 */
data class LegalDoc(val id: String, val assetPath: String)

/** 应用内许可面板的文档注册表；id / assetPath 与 `app/src/main/assets/legal/` 一一对应。 */
object LegalDocs {
    const val INDEX = "index"
    const val APACHE = "apache"
    const val ECDICT = "ecdict"
    const val NOTO = "noto"
    const val PRIVACY = "privacy"

    val DOCS: List<LegalDoc> = listOf(
        LegalDoc(APACHE, "legal/apache-2.0.txt"),
        LegalDoc(ECDICT, "legal/ecdict-mit.txt"),
        LegalDoc(NOTO, "legal/noto-ofl.txt"),
        LegalDoc(PRIVACY, "legal/privacy.md"),
    )

    fun byId(id: String): LegalDoc? = DOCS.firstOrNull { it.id == id }
}

/** 法律文本读取端口：生产走 Android AssetManager，JVM 截图/单测可注入文件加载器。 */
fun interface LegalTextLoader {
    fun load(assetPath: String): String
}

/** 生产加载器：从 APK assets 以 UTF-8 读取全文；任何 IO 异常退化为空串（UI 显示读取失败文案）。 */
class AndroidAssetLegalLoader(private val context: Context) : LegalTextLoader {
    override fun load(assetPath: String): String =
        runCatching {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
}

/**
 * 应用内「开源许可与法律信息」面板（候选 #1/#11/#13 的应用内闭环面）。
 *
 * - [docId] == [LegalDocs.INDEX]：索引态，WsPanel 内四个文档入口（压栈
 *   `SubRoute.Legal(id)`，返回逐层回索引 → 设置），底部「在 GitHub 查看源代码」
 *   经系统浏览器打开仓库（本应用不申请 INTERNET 权限，联网发生在浏览器侧）。
 * - 文档态：[SubRouteScaffold] 自带 verticalScroll，WsPanel 内以 MetaSize /
 *   20sp 行高 / TextSecondary 渲染全文（Apache 约 11KB 可滚动）；读取为空时
 *   显示 [io.github.boulea7.wordspace.i18n.WordSpaceCopy.legalLoadFailed]。
 */
@Composable
fun LegalScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    docId: String,
    loader: LegalTextLoader = AndroidAssetLegalLoader(LocalContext.current),
) {
    val copy = controller.copy
    val context = LocalContext.current

    fun openDoc(id: String) {
        actions.haptic.confirmSelection()
        actions.cue.playClickCue()
        controller.openSub(SubRoute.Legal(id))
    }

    if (docId == LegalDocs.INDEX) {
        SubRouteScaffold(
            title = copy.legalTitle,
            backLabel = copy.decksBack,
            onBack = controller::closeSub,
        ) {
            WsPanel {
                WsButton(
                    text = copy.legalDocApache,
                    onClick = { openDoc(LegalDocs.APACHE) },
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.fillMaxWidth(),
                )
                WsButton(
                    text = copy.legalDocEcdict,
                    onClick = { openDoc(LegalDocs.ECDICT) },
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.fillMaxWidth(),
                )
                WsButton(
                    text = copy.legalDocNoto,
                    onClick = { openDoc(LegalDocs.NOTO) },
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.fillMaxWidth(),
                )
                WsButton(
                    text = copy.legalDocPrivacy,
                    onClick = { openDoc(LegalDocs.PRIVACY) },
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            WsButton(
                text = copy.legalOpenRepo,
                onClick = {
                    actions.haptic.confirmSelection()
                    actions.cue.playClickCue()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)),
                        )
                    }
                },
                tone = WsTone.PRIMARY,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        val doc = LegalDocs.byId(docId)
        val title = when (docId) {
            LegalDocs.APACHE -> copy.legalDocApache
            LegalDocs.ECDICT -> copy.legalDocEcdict
            LegalDocs.NOTO -> copy.legalDocNoto
            LegalDocs.PRIVACY -> copy.legalDocPrivacy
            else -> copy.legalTitle
        }
        val text = remember(docId, loader) { doc?.let { loader.load(it.assetPath) }.orEmpty() }
        SubRouteScaffold(
            title = title,
            backLabel = copy.decksBack,
            onBack = controller::closeSub,
        ) {
            WsPanel {
                if (text.isBlank()) {
                    Text(
                        text = copy.legalLoadFailed,
                        fontSize = WordSpaceTokens.MetaSize,
                        color = WordSpaceTokens.TextSecondary,
                    )
                } else {
                    Text(
                        text = text,
                        fontSize = WordSpaceTokens.MetaSize,
                        lineHeight = 20.sp,
                        color = WordSpaceTokens.TextSecondary,
                    )
                }
            }
        }
    }
}

/** 参赛/开源仓库地址；仅由系统浏览器打开，应用自身不声明网络权限。 */
private const val REPO_URL = "https://github.com/Boulea7/wordspace-xr"
