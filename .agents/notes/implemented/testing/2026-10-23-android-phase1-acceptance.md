# Agent Note: Android 试用包和验证记录

Status: implemented

## Problem

旧版设备证据容易被误用到修订后的交互，专用模拟器受阻时也需要继续交付。

## Decision

按[Android 规格](../../../../docs/plans/phase-1-android-input.md)选择实际操作。开发包可先交付，记录产品提交和待测项。现有 `android-phase1.yml` 提供指定分支的宿主、双 ABI 编译和 API 35 专项，按需使用。

## Alternatives considered

统一等待所有专项通过会延迟试用。原生构建、手动操作与自动化各自记录结果，能更早发现交互偏差。

## Consequences

旧版删除手势和候选设置可参考原有记录。字母选择、切换布局与组词点击按新版交互分别确认。

## Verification

- [b7a3929 的运行](https://github.com/hikjesen/Translilas/actions/runs/39961643849)完成 full 双 ABI 构建和 API 35 三项专项。旧 APK 的 SHA-256 为 `ed9611f196303b02165d558e873e577f5b5f5602ca92df9c8f2cc5b5ffb78b70`。
- [72cbd45 的运行](https://github.com/hikjesen/Translilas/actions/runs/40995583728)在 scope 步骤结束，宿主、APK 构建和设备专项均跳过。修复版需另取试用结果。
