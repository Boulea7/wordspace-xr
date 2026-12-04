package io.github.boulea7.wordspace.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.ArrowRight
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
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
 * 随包 `.txt` 法律资产的硬换行重排（glass 评审 P2-7）。
 *
 * Apache / ECDICT / Noto 资产按约 77 列硬换行并带续行缩进；直接渲染会在窄阅读列里
 * 出现大量参差短行。这里按空行切段落块，块内每行 trim 后以单个空格连接（硬换行与
 * 缩进消失，交给 Compose 按 680dp 阅读列软换行），块间以 `\n\n` 保留段落空行。
 * `legal/privacy.md` 是 Markdown 原文，不经过本函数（最小 Markdown 渲染不在本轮）。
 */
internal object LegalTextReflow {
    private val paragraphSeparator = Regex("\\n\\s*\\n")

    fun reflow(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw.split(paragraphSeparator)
            .map { block ->
                block.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }
}

/**
 * 应用内「开源许可与法律信息」面板（候选 #1/#11/#13 的应用内闭环面）。
 *
 * - [docId] == [LegalDocs.INDEX]：索引态，WsPanel 内四个左对齐导航行
 *   （[LegalIndexRow] + 1dp 发丝分隔，glass 评审 P2-6）压栈
 *   `SubRoute.Legal(id)`，返回逐层回索引 → 设置），底部「在 GitHub 查看源代码」
 *   经系统浏览器打开仓库（本应用不申请 INTERNET 权限，联网发生在浏览器侧）。
 * - 文档态：[SubRouteScaffold] 自带 verticalScroll，WsPanel 内以 MetaSize(15sp) /
 *   24sp 行高 / TextSecondary 渲染；`.txt` 资产先经 [LegalTextReflow] 重排并限制
 *   680dp 居中阅读列（P2-7），`privacy.md` 保持原文；读取为空时显示
 *   [io.github.boulea7.wordspace.i18n.WordSpaceCopy.legalLoadFailed]。
 * - [initialScrollDp] 仅 JVM 截图测试把 Apache 长文停在段落间隙 seam（P1-2），
 *   生产调用一律默认 0。
 */
@Composable
fun LegalScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    docId: String,
    loader: LegalTextLoader = AndroidAssetLegalLoader(LocalContext.current),
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val context = LocalContext.current

    fun openDoc(id: String) {
        actions.haptic.confirmSelection()
        actions.cue.playClickCue()
        controller.openSub(SubRoute.Legal(id))
    }

    fun docLabel(id: String): String = when (id) {
        LegalDocs.APACHE -> copy.legalDocApache
        LegalDocs.ECDICT -> copy.legalDocEcdict
        LegalDocs.NOTO -> copy.legalDocNoto
        LegalDocs.PRIVACY -> copy.legalDocPrivacy
        else -> copy.legalTitle
    }

    if (docId == LegalDocs.INDEX) {
        SubRouteScaffold(
            title = copy.legalTitle,
            backLabel = copy.decksBack,
            onBack = controller::closeSub,
        ) {
            WsPanel {
                // 四个文档入口改为左对齐导航行：72dp 最小行高 + 整行 clickable
                // （Role.Button，满足 60dp 热区契约）+ 右箭头；行间 1dp Hairline
                // 分隔（末行后不加），替代旧的四个居中 SECONDARY 大按钮（P2-6）。
                Column(modifier = Modifier.fillMaxWidth()) {
                    LegalDocs.DOCS.forEachIndexed { index, doc ->
                        LegalIndexRow(label = docLabel(doc.id), onClick = { openDoc(doc.id) })
                        if (index < LegalDocs.DOCS.size - 1) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(WordSpaceTokens.Hairline),
                            )
                        }
                    }
                }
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
        val title = docLabel(docId)
        val rawText = remember(docId, loader) { doc?.let { loader.load(it.assetPath) }.orEmpty() }
        // .txt 许可资产重排硬换行；privacy.md 等 Markdown 保持原文。
        val text = remember(rawText, doc) {
            if (doc?.assetPath?.endsWith(".txt") == true) LegalTextReflow.reflow(rawText) else rawText
        }
        SubRouteScaffold(
            title = title,
            backLabel = copy.decksBack,
            onBack = controller::closeSub,
            initialScrollDp = initialScrollDp,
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
                        // 680dp 居中阅读列：长许可文本在 1120dp 主窗内保持舒展行宽，
                        // 不再按资产 77 列硬换行形成窄列（P2-7）。
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .align(Alignment.CenterHorizontally),
                        fontSize = WordSpaceTokens.MetaSize,
                        lineHeight = 24.sp,
                        color = WordSpaceTokens.TextSecondary,
                    )
                }
            }
        }
    }
}

/** 法律索引的左对齐导航行：标签（17sp SemiBold 暖墨）+ 右侧 22dp 暖灰箭头。 */
@Composable
private fun LegalIndexRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .spatialHoverEffect()
            .clickable(role = Role.Button) { onClick() }
            .padding(horizontal = WordSpaceTokens.Space8, vertical = WordSpaceTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
        )
        Icon(
            imageVector = PicoIcons.Outlined.ArrowRight,
            contentDescription = null,
            tint = WordSpaceTokens.TextMuted,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 参赛/开源仓库地址；仅由系统浏览器打开，应用自身不声明网络权限。 */
private const val REPO_URL = "https://github.com/Boulea7/wordspace-xr"
