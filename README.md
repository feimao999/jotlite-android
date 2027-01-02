# JotLite for Android

[![CI](https://github.com/feimao999/jotlite-android/actions/workflows/ci.yml/badge.svg)](https://github.com/feimao999/jotlite-android/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/feimao999/jotlite-android?label=Release)](https://github.com/feimao999/jotlite-android/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)

**JotLite Android** 是 [JotLite 生态](https://github.com/feimao999/jotlite) 的纯原生安卓客户端，采用 **Kotlin + Jetpack Compose（Material 3）** 与 **纯 Rust 核心库（`jot-core` / `jot-runtime` v0.4.1）** 构建，**全程零 WebView**，启动迅速、占用极低，并与桌面端（Windows / Linux）及自建同步服务端（[`jotlite-server`](https://github.com/feimao999/jotlite-server)）100% 功能与协议互通。

---

## 核心特性

- **零 WebView 纯原生架构**：界面层使用原生 Jetpack Compose（Material 3，支持跟随系统 / 浅色 / 深色 / 纯黑 OLED），底层通过 JNI 直接复用 [`feimao999/jotlite`](https://github.com/feimao999/jotlite) `v0.4.1` 的 SQLite + FTS5 存储与同步核心。
- **现代底部四栏导航与桌面端全功能对齐**：
  - **笔记**：跨端置顶（`is_pinned`）、长按多选批量操作（批量移动、加/删标签、合并多篇笔记、批量删除）、紧凑单行 / 详细摘要视图切换、自定义排序、无视 Markdown 格式的全文检索、完整筛选胶囊与保存常用搜索（Saved Searches）、从跨端同步模板（`#template`）新建。
  - **笔记本**：多级树状折叠、Emoji 自定义图标、移动父级层级、同级自定义排序、标签管理，以及支持**整本还原已删笔记本**的回收站。
  - **待办**：未完成置顶、到期提醒设置与系统通知提醒。
  - **设置**：导入导出、定时本地自动备份、附件使用管理与孤立附件清理、同步状态诊断与完整性自检。
- **阅读预览 + 双模无损编辑**：
  - **纯原生高阶渲染（零 WebView）**：原生渲染多列 GFM 表格（支持增删行列与弹窗卡片改表）、**纯 Rust 原生 LaTeX 数学公式与 Mermaid 矢量图（支持双指缩放）**、**代码块语法高亮**、`[[WikiLink]]` 双链跳转与新建、`==高亮==`、上下标、脚注、任意文件附件按需下载与外部应用打开。
  - **篇内工具与协作**：篇内查找与替换、章节大纲（TOC）跳转与反向链接面板、**历史版本全文预览与 LCS 差异对比（红删绿增）**、同步冲突副本差异对比与一键解决、**一键发布公开只读网页分享**、字数与阅读耗时统计属性。
  - **所见即所得 & Markdown 源码编辑**：列表回车自动续行（`- [ ] ` / `- ` / `1. `）、快捷格式栏（撤销/重做、公式、代码块、双链、关联内链、插入任意文件附件、拍照/相册大图询问压缩）。
- **省电前台同步与双重加密安全**：
  - 支持 **JotLite 自建服务器**（普通账号密码 + **Authentik / OIDC 单点登录**）、**WebDAV**（支持网络代理、中途取消同步与防误删 Fail-safe）。
  - **端到端加密（E2EE）**：支持修改主密码（无需重传历史笔记）、导出 **68 位恢复密钥** 与凭恢复密钥无损重置主密码。
  - **本地数据库静态加密锁（Vault Lock，`jotlite.db.enc`）** + **纯系统指纹识别解锁**（联动多任务后台卡片防窥 `FLAG_SECURE`）。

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
