# spatial-lint（vendored）

本目录是 [spatial-lint](https://github.com/Boulea7/pico-space-pro-kit)（PICO Space Pro Kit
团队工具仓 `tools/spatial-lint`）的零依赖静态检查器副本，用于 WordSpace 仓的
SP-A11Y / CE 系列 Spatial Compose 规则门禁。

- 上游来源：`Boulea7/pico-space-pro-kit`，kit worktree HEAD
  `6d19f3c833ddd42cc15f5521264a38e599f27225`（2026-12-04 复制）。
- 许可证：MIT（见上游 `package.json` 的 `license: "MIT"` 与上游仓库 LICENSE）。
- 复制内容：`cli.mjs`、`package.json`、`README.md`、`src/`（分析器与规则）。
  上游 `test/` 与示例未复制；本仓构建与测试不依赖该工具的 npm 依赖（零依赖，Node ≥ 18）。
- 本仓用法（仓库根目录）：

  ```bash
  node tools/spatial-lint/cli.mjs --strict --ignore tools/spatial-lint/test .
  ```

  `--strict` 下任何 error/warning 都使退出码为 1；CI 的 `spatial-lint` job 运行同一命令。
- 该工具只扫描 Kotlin / AndroidManifest / Gradle / Web 等源码；本目录自身的 `.mjs`
  实现不在 Kotlin/Web 分析扩展名集合内，不会对自身产生 finding。

如上游规则更新，按上述 commit 重新复制并在本文件更新 commit SHA。
