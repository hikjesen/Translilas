# Agent Note: 按可试用和回退的范围组织变更

Status: implemented

## Problem

上游 #7045 将七个无关问题放在同一个 PR，跨平台审查和单独回退都很困难。

## Decision

Translilas 将同一使用路径的代码、测试和文档一起提交即可。相互独立、需要分别回退的功能按需拆分。使用 PR 时，完成的 issue 可用 `Fixes #N`，部分进展用 `Refs #N`。

## Alternatives considered

上游按 issue 拆分方便多人协作。个人项目按实际交付结果拆分，减少同一功能反复切分支的开销。

## Consequences

维护者可直接获得完整可试用的改动。分支、issue 和 PR 均按[个人开发约定](../../../../AGENTS.md)选用。
