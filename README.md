# 极速整理（FastTidy）

仿「一刻相册」极速整理交互重写的独立 Android 相册整理工具。纯原生 Java 实现，**无任何第三方依赖**，不使用 Gradle，直接通过 Android SDK 命令行工具打包签名。

## 功能概览

- **卡片式极速整理**：左右滑动切换照片/视频，点击底部相册一键归档（带飞入封面动画），上滑进入待删除区并二次确认；右滑可回看上一张
- **相册管理**：相册与 `DCIM/极速整理/` 下的真实子文件夹一一对应，支持新建、长按拖动排序、长按删除（内容退回「未整理」）
- **图库**：全部 / 未整理 / 已整理分类、按时间分组的瀑布流（自适应 2~6 列）；长按进入多选，支持批量删除、整理到相册、移回未整理
- **全屏查看器**：图片缩放查看、水平 1:1 平移翻页、文件信息；视频默认静音/暂停并显示封面，支持长按 2× 倍速、横滑调进度、静音切换
- **快捷移动与删除**：拥有「所有文件访问权限」时直接通过 MediaStore 免确认移动/删除，无权限时回退系统确认弹窗；保留应用内删除二次确认与移动日志
- **主题与适配**：微信绿 / 哔哩粉 / 经典橙 / 霓虹红四套主题；支持平板与悬浮窗尺寸、循环动画新手引导

## 技术信息

- 包名：`com.fasttidy.gallery`
- minSdk 26 / targetSdk 35 / versionName 1.0.0 (versionCode 4)
- 目录结构：`app/src/main/java`（Java 源码）、`app/src/main/res`（资源与 layout）、`app/src/main/AndroidManifest.xml`、`build.sh`（构建脚本）

## 构建

环境要求：JDK 17、Android SDK platform 35、build-tools 35.0.0、Python 3。

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export FASTTIDY_KS_PASS='你的签名密码'
bash build.sh
```

输出到 `../deliverables/极速整理-v1.0.0.apk`。若 `keystore/fasttidy.p12` 不存在，脚本会按 `FASTTIDY_KS_PASS` 自动创建；也可通过 `FASTTIDY_KEYSTORE` 指定已有 keystore。

## 说明

- 仓库不包含签名私钥（`keystore/`）、构建中间产物（`build/`）与 APK 成品，均已在 `.gitignore` 中忽略。
- 签名密码仅从环境变量读取，不写入脚本。
- 尚未在真机/模拟器上完成自动化实测，欢迎反馈问题。
