# Contributing to 水杉输入法

感谢参与水杉输入法共享客户端。所有工作先遵循 [AGENTS.md 的项目级优先要求](../AGENTS.md#项目级优先要求mvp-与-p0p3)：以 MVP 为主，内部按证据、实际影响范围和可恢复性分为 P0–P3，再决定顺序与投入，避免重复测试。提交改动前，请阅读 [ARCHITECTURE.md](../docs/ARCHITECTURE.md) 了解分层方式、不能打破的四条边界、验证入口和各平台的验证覆盖面，[变更记录](../docs/CHANGELOG.md)里是历次改动。编码代理的其他操作约定也在 [AGENTS.md](../AGENTS.md)。

## 开发流程

1. 从远端实际默认分支（当前为 `origin/develop`）创建独立分支或 worktree，放在仓库外的 `~/worktrees/<feature>/` 下；不要在共享主工作区切换分支。
2. 保持改动聚焦；目录或命名整理应同步更新构建文件、测试和文档引用。
3. 按实际影响范围选择验证：Rust 改动运行相关测试、`cargo fmt` 和 `cargo clippy`；前端改动运行相关类型检查和构建；原生宿主改动运行受影响平台的对应验证。已有充分且仍适用的结果直接复用，只有新改动、失败或证据缺口才扩大验证。目录整理必须同时更新构建文件、测试路径和平台 README。
4. 提交前检查 `git diff --check`；涉及编译边界时使用 `scripts/verify-local.sh --quick`。纯文档改动只检查内容、链接与差异，修改决策笔记时另跑已有笔记校验，不启动无关编译或整套测试。
5. 新增文本契约检查时，把它写成 `scripts/test-<name>.py` 即可：`scripts/run-checks.sh` 会自动发现并执行 `scripts/` 下每一个 `test-*.py`，阶段名取自文件名，不需要再去脚本里登记；`verify-local.sh` 的每次运行（包括 `--quick`）和 `Core CI` 的 contracts job 都跑它。因为没有登记这一步，检查必须能在任何贡献者的机器和 CI 的 ubuntu runner 上直接运行：缺少它需要的工具链或输入（pnpm、参考仓库、Android SDK、交叉编译器等）时，打印一行 `skipped: <原因>` 并以 0 退出，而不是失败。确实不能无参运行的检查（需要参数、需要加锁，或由别的门禁负责执行），在 `scripts/run-checks.sh` 的 `special_checks` 里写成 `名字=负责执行它的脚本`（没有任何门禁执行的，写成说明如何手动运行它的文档）；`contract check registry` 阶段会在该脚本没有实际调用它、该文档没有提到它、或脚本已不存在时失败。
6. 使用 Conventional Commits，例如 `fix(linux): ...`、`refactor(android): ...` 或 `docs: ...`。每个可验证切片独立提交；合并前确认验证证据适用于最终改动，不重复执行已经覆盖同一代码与环境的检查。

不要提交真实输入、凭据、个人资料、生成目录或本机配置。测试数据应使用合成值。

## Pull request

描述问题、行为变化和验证结果：在哪个平台上跑了哪些命令，得到什么。CI 会在 Pull Request 上运行，本地检查按项目级优先要求选择；不能用没有覆盖实际风险的检查宣称验证通过。

GitHub 的 issue 和 PR 模板会提醒贡献者使用合成输入、列出实际验证并补充第三方许可证信息。安全漏洞、凭据泄露、真实输入或进程边界问题不要通过公开 issue/PR 报告，请按 [安全策略](SECURITY.md) 私下提交。
