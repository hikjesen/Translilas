# Agent Note: 中文全拼九键选择字母与组词内编辑

Status: implemented

## Problem

中文拼音消歧无法直接逐字拼出任意英文。点击组词中段时，编辑器还可能释放组词标记并导致候选丢失。

## Decision

[PR #3](https://github.com/hikjesen/Translilas/pull/3) 在中文全拼九键侧栏并列显示独立字母与拼音选项，英文使用标准 QWERTY 26 键。选字母时撤销本次预编辑并提交单个字符，校验输入连接、文档和代次。组词内点击映射到引擎光标，标记丢失时核对原文后恢复。

## Alternatives considered

拼音 initial 只影响声母，词典预测无法覆盖任意拼写。字面选择沿用已有侧栏，允许连续使用相同数字键。

## Consequences

当前交互和试用样例见[Android 规格](../../../../docs/plans/phase-1-android-input.md)。本条记录修复分支的实现，旧提交的验证范围见[版本记录](../testing/2026-10-23-android-phase1-acceptance.md)。
