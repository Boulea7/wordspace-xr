package io.github.boulea7.wordspace.legal

import io.github.boulea7.wordspace.ui.LegalDocs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 应用内法律面板的资产守卫（候选 #1/#11/#13）：
 * - 四份法律文本存在且 >500B，关键许可/隐私标记齐全；
 * - [LegalDocs] 的四个 id / assetPath 与 assets/legal 下文件一一对应。
 *
 * 资产目录解析沿用 StoreScreenFixtures.bundledSeeds 的多候选写法
 * （Gradle 测试工作目录为 app/，也兼容从仓库根或 IDE 运行）。
 */
class LegalAssetsTest {

    private val assetsDir: File by lazy {
        listOf(
            File("src/main/assets"),
            File("../app/src/main/assets"),
            File(System.getProperty("user.dir"), "src/main/assets"),
            File("/Users/ln/Developer/Personal/wordspace-xr/app/src/main/assets"),
        ).first { File(it, "legal").isDirectory }
    }

    @Test
    fun legalAssetFilesExistAndCarryRequiredMarkers() {
        val expected = mapOf(
            "legal/apache-2.0.txt" to listOf("Apache License", "Version 2.0"),
            "legal/ecdict-mit.txt" to listOf("MIT License"),
            "legal/noto-ofl.txt" to listOf("SIL OPEN FONT LICENSE"),
            "legal/privacy.md" to listOf("隐私政策"),
        )
        expected.forEach { (assetPath, markers) ->
            val file = File(assetsDir, assetPath)
            assertTrue("missing legal asset: $assetPath (resolved under ${assetsDir.absolutePath})", file.exists())
            assertTrue("legal asset too small: $assetPath (${file.length()}B)", file.length() > 500L)
            val text = file.readText(Charsets.UTF_8)
            markers.forEach { marker ->
                assertTrue("$assetPath missing marker: $marker", text.contains(marker))
            }
        }
    }

    @Test
    fun legalDocsRegistryMapsOneToOneToAssets() {
        assertEquals("index sentinel", "index", LegalDocs.INDEX)
        assertEquals(
            listOf("apache", "ecdict", "noto", "privacy"),
            LegalDocs.DOCS.map { it.id },
        )
        assertEquals(
            listOf(
                "legal/apache-2.0.txt",
                "legal/ecdict-mit.txt",
                "legal/noto-ofl.txt",
                "legal/privacy.md",
            ),
            LegalDocs.DOCS.map { it.assetPath },
        )
        LegalDocs.DOCS.forEach { doc ->
            assertTrue(
                "LegalDocs.${doc.id} asset missing: ${doc.assetPath}",
                File(assetsDir, doc.assetPath).exists(),
            )
            assertEquals(doc, LegalDocs.byId(doc.id))
        }
        assertEquals(null, LegalDocs.byId("unknown"))
    }
}
