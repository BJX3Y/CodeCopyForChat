# CodeCopyForChat

一个 IntelliJ IDEA 插件，用于把编辑器选中代码或项目视图中的文件信息，快速整理成适合发给 AI 的可读内容。

## 功能

### 1. Copy For Chat

#### 编辑器右键菜单
- 对选中的代码生成 AI 友好的格式
- 自动包含：
  - 相对项目路径
  - 行号范围
  - Markdown 代码块

示例：

```text
// File: src/main/kotlin/com/example/codecopychat/CopySelectionForChatAction.kt (Lines 10-20)
```kotlin
...
```
```

#### 项目视图右键菜单
- 对选中的文件生成 AI 可读的文件清单

单文件示例：

```text
// Relevant file:
- src/main/resources/META-INF/plugin.xml
```

多文件示例：

```text
// Relevant files:
- src/main/resources/META-INF/plugin.xml
- src/main/kotlin/com/example/codecopychat/CopySelectionForChatAction.kt
```

### 2. Copy To Terminal

#### 编辑器右键菜单
- 使用与 `Copy For Chat` 完全一致的内容格式
- 自动复制到系统剪贴板
- 自动粘贴到**当前选中的 Terminal session**
- 不会自动执行

#### 项目视图右键菜单
- 使用与项目视图 `Copy For Chat` 完全一致的内容格式
- 自动复制到系统剪贴板
- 自动粘贴到**当前选中的 Terminal session**
- 不会自动执行

## 菜单位置

- 编辑器右键菜单：
  - `Copy For Chat`
  - `Copy To Terminal`
- 项目视图右键菜单：
  - `Copy For Chat`
  - `Copy To Terminal`

## 快捷键

- `Copy For Chat`（编辑器）
  - macOS: `ctrl alt C`

## 开发

### 构建

```bash
./gradlew build
```

### 运行插件开发实例

```bash
./gradlew runIde
```

## 依赖

- IntelliJ Platform 2024.1
- Terminal 插件：`org.jetbrains.plugins.terminal`

## 接下来的实现计划

- 定制配置页面，支持按照用户配置生成固定格式文案
- 支持复制内容时识别并标注文案对应的是函数名、变量名等语义信息
