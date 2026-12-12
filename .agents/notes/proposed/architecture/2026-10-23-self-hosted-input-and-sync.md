# Agent Note: 个人服务与双端上屏

Status: proposed

## Problem

维护者需要 Android、Windows 与个人服务器共享数据，并通过手机向电脑输入文字。

## Proposal

按[功能路线](../../../../docs/plans/self-hosted-roadmap.md)复用[已有中继](../../../../docs/cloud-clipboard-relay.md)，先打通短文本。Windows 先验证本机上屏，再接授权会话。Android 键盘、长文扩容、统计、词库和资源分发独立推进。

## Alternatives considered

统一重建所有云接口会延迟首次使用。分开验证传输和目标输入能更早定位实际限制。

## Acceptance criteria

每项按路线单独交付。完整目标包括三端持久同步、离线收敛、官方传输隔离、双端同时上屏、去重和可选退出清空。

## Risks

移动焦点和断线时暂停远程输入。个人数据仅发往授权目标，持久化变更保留原有数据。
