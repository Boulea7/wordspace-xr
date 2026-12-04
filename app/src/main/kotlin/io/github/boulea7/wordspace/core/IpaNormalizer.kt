package io.github.boulea7.wordspace.core

/**
 * IPA 音标字符规范化（纯 Kotlin，不依赖 Android）。
 *
 * 随包 TSV（`app/src/main/assets/decks/` 目录下的 `*.tsv` 文件）的音标列混入了西里尔字母与
 * 历史遗留形似字符：它们在视觉上与 IPA 符号几乎一致，但码点不同，会导致
 * 字体回退、朗读/检索与跨工具交换异常。典型如：
 * - 西里尔舒瓦字母 `ә` U+04D9（及大写 `Ә` U+04D8）→ IPA 中央元音 `ə` U+0259；
 * - 西里尔乌克兰语 IE `є` U+0454（及大写 `Є` U+0404）→ IPA 开前不圆唇元音 `ɛ` U+025B；
 * - 西里尔阿布哈兹 Dze `ӡ` U+04E1（及大写 `Ӡ` U+04E0）→ IPA 浊后龈擦音 `ʒ` U+0292；
 * - 西里尔 O `о` U+043E / `О` U+041E → IPA 开后圆唇元音 `ɔ` U+0254；
 * - 西里尔 A `а` U+0430 / `А` U+0410 → IPA 开后不圆唇元音 `ɑ` U+0251；
 * - 西里尔乌克兰语 I `і` U+0456 / `І` U+0406 → 拉丁 `i` U+0069 / `I` U+0049。
 *
 * 规范化只做**码点级一对一替换**，不改变重音/长音记号（TSV 沿用 ASCII `'` 与 `:`
 * 表示重音与长音，属于既有词库约定），也不触碰已是合法 IPA 的字符
 * （如 `ʃ` U+0283、`ŋ` U+014B、`ɡ` U+0261）。
 *
 * 应用点在 [DeckParser] 的行映射（音标单元格），因此内置 TSV 源文件保持不变，
 * 而 CSV / TSV / Anki 等所有经解析器进入应用的音标都会被规范化。
 */
object IpaNormalizer {

    /**
     * 西里尔/遗留形似字符 → 规范 IPA（或拉丁）码点的完整映射。
     * 键与值均为 BMP 单字符；新增映射时必须在 `IpaNormalizerTest` 中逐条覆盖。
     */
    val LOOKALIKE_MAP: Map<Char, Char> = linkedMapOf(
        // 西里尔舒瓦（Cyrillic Schwa）→ IPA schwa。
        'Ә' to 'ə', // U+04D8 → U+0259
        'ә' to 'ə', // U+04D9 → U+0259（随包词库实际出现 1395 次）

        // 西里尔乌克兰语 IE → IPA open-mid front unrounded vowel。
        'Є' to 'ɛ', // U+0404 → U+025B
        'є' to 'ɛ', // U+0454 → U+025B（随包词库实际出现 33 次）

        // 西里尔阿布哈兹 Dze → IPA voiced postalveolar fricative ezh。
        'Ӡ' to 'ʒ', // U+04E0 → U+0292
        'ӡ' to 'ʒ', // U+04E1 → U+0292

        // 西里尔 O → IPA open-mid back rounded vowel。
        'О' to 'ɔ', // U+041E → U+0254
        'о' to 'ɔ', // U+043E → U+0254

        // 西里尔 A → IPA open back unrounded vowel alpha（词库 /pɑ:t/ 约定）。
        'А' to 'ɑ', // U+0410 → U+0251
        'а' to 'ɑ', // U+0430 → U+0251

        // 西里尔白俄罗斯/乌克兰 I → 拉丁 I/i。
        'І' to 'I', // U+0406 → U+0049
        'і' to 'i', // U+0456 → U+0069
    )

    /**
     * 把 [input] 中的每个形似字符替换为规范 IPA 码点；其余字符原样保留。
     * 纯函数、无 Android 依赖、不做大小写折叠（音标字段按小写约定书写）。
     */
    fun normalize(input: String): String {
        if (input.isEmpty() || LOOKALIKE_MAP.isEmpty()) return input
        val out = StringBuilder(input.length)
        for (ch in input) {
            out.append(LOOKALIKE_MAP[ch] ?: ch)
        }
        return out.toString()
    }

    /** 文本中是否仍含西里尔区块 U+0400–U+04FF 的码点（全词库守卫用）。 */
    fun containsCyrillic(input: String): Boolean =
        input.any { it.code in CYRILLIC_BLOCK }

    /** 西里尔 Unicode 区块范围（U+0400–U+04FF）。 */
    private val CYRILLIC_BLOCK: IntRange = 0x0400..0x04FF
}
