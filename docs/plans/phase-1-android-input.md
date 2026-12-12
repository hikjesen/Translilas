# Android 键盘交互与试用

当前目标是让维护者拿到原生 APK，直接用中文九键输入中英文、编辑组词、调整分页。各项可以分别交付。服务器和 Windows 工作按[功能路线](self-hosted-roadmap.md)独立推进。

## 从哪个版本开始

[PR #3](https://github.com/hikjesen/Translilas/pull/3) 在 [PR #2](https://github.com/hikjesen/Translilas/pull/2) 的基础上修正了字母入口、英文布局和组词内点击。修复分支提交 `72cbd45` 的[专项运行](https://github.com/hikjesen/Translilas/actions/runs/40995583728)停在准备步骤，APK 构建和设备测试被跳过。下一步从包含这些修复的代码构建试用包。

[旧版 b7a3929 的 API 35 记录](https://github.com/hikjesen/Translilas/actions/runs/39961643849)可供核对删除手势和分页。新版字母入口、英文布局和组词编辑按下表重新试用。

## 核心操作

| 操作 | 期望结果 |
| --- | --- |
| 中文全拼九键点 GHI | 侧栏可选英g、英h、英i，同时保留原拼音选项和中文候选 |
| 依次点 GHI→g、GHI→i、TUV→t、GHI→h、TUV→u、ABC→b | 直接得到 `github`，无需切换输入模式、长按每个字母或命中词库 |
| 重复点同一键、选 i、混合大小写、拼写生词 | 能得到 `hh`、`i`、`GitHub`、`qzxvhh`，各字符独立追加 |
| 切换到英文再切回来 | 英文固定标准 QWERTY 26 键，返回中文后恢复所选中文布局，重复切换也保持一致 |
| 组词中点输入框内的拼音中段，再修改并选词 | 光标移到对应组码位置，候选保留并随编辑更新，可继续选词上屏 |
| 已上屏前缀后输入一键或多键组词，删除键左滑或长按 | 清除未提交组词，已上屏前缀保持原样 |
| 在“键盘 → 布局”调整每页候选数 | 3–10 逐档可选，重开设置仍保留，候选充足时按所选数量分页，翻页后选词正确 |

## 字母、拼音与光标

- 中文全拼九键每次选字面字母时撤销本次数字产生的预编辑，再向当前输入框提交一个字符。保留原中文声母消歧、组字、选词和分词。字母选择与拼音 `initial` 分开，词典预测可作为辅助。
- 支持大小写、单字符退格、撤销待选、空格、回车、数字和符号。提交失败保留可重试状态。刷新、重启连接、切换输入框或输入法后，旧回调不得把字母写进新输入框，已上屏文字不丢失、不重复。
- 点击组词内部时把可见文本位置映射到引擎光标，考虑音节分隔符和已选词前缀。编辑器丢失组词标记时先核对原文再恢复。点到组词外或选择一段文本时沿用正常编辑行为。
- 代码入口在 `platforms/android/java/app/msime/android/` 下的 `core/ImeLayoutRows.java`、`core/MSIMEInputService.java`、`keyboard/EnglishNineKeyState.java` 和 `policy/InlineCompositionCaretPolicy.java`。

## 删除手势

- 普通短按在松手时退格一次。无组词时左滑保留已上屏文字，长按继续加速连删。上滑沿用快速删除光标前文字的范围，保留下滑撤回。
- 有组词时左滑在松手确认后清空，长按清空后停止本次连删。左滑手感可从 32 dp、水平位移至少为垂直位移 1.5 倍开始试。首次识别方向后锁定，松手不补删。系统取消、多指介入、键盘收起或焦点改变时撤销待执行动作。
- 从 `ImeLetterRows.bindBackspaceRepeat`、`BackspaceGesturePolicy`、`BackspaceSwipePolicy` 和 `MSIMEInputService.discardComposition` 继续调整。手势手感优先在九键和 26 键的实际键面上试。

## 候选分页

使用现有 `candidate_page_size`，默认 6，滑块步长 1。共享配置仍接受 1–10，历史 1、2 显示原值说明，只有用户主动调整后才改写。松手保存一次，复用 revision 冲突检测，保存失败时显示提示并重读。

组词时延后应用，保留当前候选和选择身份。分别试 3、6、10 的保存、翻页与上屏。窄屏可横向滚动，候选不足一页时按实际数量显示。入口为 `KeyboardOptionsPage`、`KeyboardSheets`、`HostStore` 和共享偏好。

## 拿到试用包

按 [Android 原生构建说明](../../platforms/android/README.md)使用 `platforms/android/build-apk.sh`，选包含全拼九键的版本。优先交付 `msime-android.apk`、对应提交及最短试用步骤。开发签名包可以先试，设备反馈后再调手感。

按变化选用纯 Java 回归、`platforms/android/check-host.sh` 或真机操作。含阶段脚本的分支也可用 `platforms/android/tests/device/phase1.sh` 跑 API 35 专项。双 ABI、全版本矩阵和专用模拟器按实际需要安排。组词中点击、保留候选及继续改字要在真实编辑器中试，单独记录结果。
