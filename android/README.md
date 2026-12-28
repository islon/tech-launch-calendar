# AIDO 科技日程 · Android App

把 [科技发布会日历](https://islon.github.io/tech-launch-calendar/) 装进安卓手机：看日程、看日程新闻，并能把日程一键导入手机自带日历（或导出 `.ics` / 用订阅链接长期同步）。

## 功能

| 能力 | 说明 |
| --- | --- |
| 日程 | WebView 加载线上站，默认「未举办（未来）」视图，标签页长按可刷新 |
| 新闻 | 直接进入全屏「日程新闻」信息流（站内 `#news`），系统返回键逐级返回 |
| 一键导入 | 首页主按钮默认导入「未来 90 天」，全部导入收进「其他导入方式」；写入系统日历（CalendarContract）带提醒，重复自动跳过 |
| 单条导入 | 展开「看看会导入哪些日程」后点某一条，即可只导入这一场 |
| 导出 / 订阅 | 复制 `dist/all.ics` 订阅链接；保存 `.ics` 到「下载」；通过微信/钉钉/邮件分享 `.ics` |
| 离线兜底 | 断网时展示离线页，并内置 152 条日程快照；导入页可联网刷新到最新 `data/events.csv` |

## 安装

1. 手机浏览器打开 <https://islon.github.io/tech-launch-calendar/dist/AIDO-TechCalendar-1.1.0.apk> 下载；
2. 首次安装需允许「安装未知来源应用」；
3. 打开后进入「导入」页，按提示授予日历权限即可批量写入。

> 应用为自签名（非应用商店分发），签名证书 `android/keystore/aido.keystore` 随仓库保留，后续版本可直接覆盖安装升级。

## 构建

不依赖 Gradle，直接 `aapt2 + javac + d8 + zipalign + apksigner`：

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk   # 需要 platforms/android-35 + build-tools/34.0.0
export JAVA_HOME=/path/to/jdk17
bash android/build_apk.sh
# 产物：android/out/AIDO-TechCalendar-1.0.0.apk
```

构建脚本会先把 `data/events.json`、`dist/all.ics` 打进 `assets/` 作为离线兜底数据。

## 结构

```
android/
├── AndroidManifest.xml
├── build_apk.sh              # 一键构建
├── keystore/aido.keystore    # 自签名证书（口令 aido2027）
├── tools/gen_icons.py        # 生成各密度启动图标
└── app/src/main/
    ├── java/io/islon/aido/
    │   ├── MainActivity.java      # WebView + 底部三档导航
    │   ├── ImportActivity.java    # 导入 / 导出 / 订阅
    │   ├── EventRepo.java         # 日程数据（线上 CSV 缓存 + 内置快照）
    │   ├── CalendarWriter.java    # CalendarContract 批量写入
    │   ├── Ics.java               # 生成 .ics
    │   └── ShareProvider.java     # content:// 共享 .ics
    ├── assets/                    # events.json / all.ics / offline.html（构建时生成）
    └── res/                       # 主题、颜色、图标
```

## 版本

- 1.1.0（versionCode 2，2026-12-28）：导入页重构为「一个主按钮 + 其他方式抽屉 + 折叠预览」，导入完成后主按钮变为「打开日历查看」。
- 1.0.0（versionCode 1，2026-12-28）：首版。
