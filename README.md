# JotLite for Android

[![CI](https://github.com/feimao999/jotlite-android/actions/workflows/ci.yml/badge.svg)](https://github.com/feimao999/jotlite-android/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/feimao999/jotlite-android?label=Release)](https://github.com/feimao999/jotlite-android/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)

**JotLite Android** 是 [JotLite 生态](https://github.com/feimao999/jotlite) 的纯原生安卓客户端，采用 **Kotlin + Jetpack Compose（Material 3）** 与 **纯 Rust 核心库（`jot-core` / `jot-runtime`）** 构建，**全程零 WebView**，启动迅速、占用极低，并与桌面端（Windows / Linux）及自建同步服务端（[`jotlite-server`](https://github.com/feimao999/jotlite-server)）100% 无缝互通。

---

## 核心特性

- **零 WebView 纯原生架构**：界面层使用原生 Jetpack Compose（Material 3，支持跟随系统 / 浅色 / 深色 / 纯黑 OLED），底层通过 JNI 直接复用 [`feimao999/jotlite`](https://github.com/feimao999/jotlite) 的 SQLite + FTS5 存储与同步核心。
- **现代底部四栏导航**：**笔记**、**笔记本**（多级树状折叠、标签与回收站切换）、**待办**（支持到期系统通知提醒）、**设置**，彻底告别侧滑抽屉与全面屏返回手势冲突。
- **阅读预览 + 双模无损编辑**：
  - **阅读预览模式（默认打开防误触）**：原生渲染多列 GFM 表格（平滑横向滑动、`<br>` 单元格换行）、`==高亮==`、`&nbsp;` 空行、`* * *` 分割线、任务复选框直接点按勾选、图片双指缩放预览。
  - **所见即所得（可视化）编辑模式**：正文隐藏 Markdown 符号原地改字；**点按多列表格任意一行直接弹出纵向表单编辑卡片**，手机窄屏改表清晰不乱且绝不破坏排版。
  - **Markdown 源码编辑模式**：原生语法着色 + 软键盘上方快捷格式栏（撤销/重做、粗体、斜体、`==高亮==`、标题、待办、表格符号、拍照/相册插图）。
- **省电前台同步与按需附件缓存**：
  - 支持 **JotLite 自建服务器**（普通账号密码 + **Authentik / OIDC 单点登录**）、**WebDAV** 与 **端到端加密（E2EE）**。
  - 仅在打开 App 前台期间及保存修改时自动增量同步，**切出或关闭 App 后零后台常驻、零耗电**。
  - 默认启用 **按需自动下载图片附件**（秒拉全部文字笔记，点开带图笔记再自动拉取并本地缓存，也支持一键离线缓存全部附件）。
- **纯指纹锁与隐私集成**：
  - **纯系统指纹识别解锁**（限定硬件生物识别，绝不回退弹出系统锁屏密码框），支持 `立即 / 1 分钟 / 5 分钟` 切后台重锁超时，开启后自动联动多任务后台卡片防窥（`FLAG_SECURE`）。
  - **可动态隐藏的系统分享剪藏**（关闭开关后自动从系统分享菜单彻底移除图标，绝不占位置）与 **拍照 / 相册大图插入询问压缩**。

---

## 下载安装

前往 [**Releases 页面**](https://github.com/feimao999/jotlite-android/releases) 下载对应安装包（使用固定正式签名，后续更新可直接覆盖安装）：

| 安装包 | 适用设备 |
| :--- | :--- |
| `JotLite-Android-v*-arm64-v8a.apk` | **推荐**：绝大多数现代 64 位安卓手机真机（单架构超轻体积） |
| `JotLite-Android-v*-universal.apk` | 通用包（含 `arm64-v8a` 与 `x86_64`，兼容电脑安卓模拟器） |

---

## 关联仓库

- **桌面客户端 & Rust 核心库（Windows / Linux / Web Clipper）**：[`feimao999/jotlite`](https://github.com/feimao999/jotlite)
- **自建同步与 Web 管理服务端（Docker / Rust Static）**：[`feimao999/jotlite-server`](https://github.com/feimao999/jotlite-server)

---

## 开源许可

本项目基于 [GNU Affero General Public License v3.0 or later (AGPL-3.0-or-later)](./LICENSE) 开源发布。
