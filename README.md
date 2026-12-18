# 影视追踪（Yingshi Tracker）

一个基于 Jetpack Compose 的影追剧 Android 应用，支持 TMDb 数据查询、看单管理、上映提醒与桌面小组件。

## 功能

- **搜索与添加**：通过 TMDb 在线搜索电影 / 剧集，一键加入看单，自动抓取海报、分类、上映日期
- **看单管理**：状态（想看 / 在看 / 已看 / 弃看）、19 个分类筛选、批量管理与批量操作
- **详情页**：简介、演职员、预告片（应用内播放或跳 YouTube）、相似影片推荐
- **剧集追更**：按季 / 集记录观看进度，标记单集或整季看完
- **观影统计**：总量、状态分布、分类分布、月度柱状图、评分分布
- **年度报告**：按年份汇总最爱分类、最高评分、等待最久的影片
- **上映提醒**：WorkManager 周期检查，通知内可直接「标记已看」或「稍后提醒」
- **桌面小组件**：展示即将上映影片，支持在桌面直接标记看过，多部影片轮换显示
- **数据备份**：一键导出 / 导入 JSON，实现迁移与恢复
- **分享链接**：生成 `yingshi://` deep link，他人在装有本应用时可跳转到对应影片

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- MVVM（AndroidViewModel + StateFlow）
- Room（版本 6，含完整迁移链）、DataStore
- WorkManager、AppWidget / RemoteViews、PendingIntent
- Coil 图片加载、WebView 内嵌播放

## 环境要求

- JDK 17 或 21
- Android SDK，compileSdk 36，minSdk 26
- Gradle 8.13 / AGP 8.13.1 / Kotlin 2.0.21

## 版本

当前版本：v1.9

## 推送说明

仓库使用直连方式推送（无需代理）。若推送失败，运行 `.\scripts\fix-github-ip.ps1` 自动挑选可用 IP。

## 构建

```bash
./gradlew :app:assembleDebug
```

APK 输出路径：`app/build/outputs/apk/debug/app-debug.apk`

## 测试

```bash
./gradlew :app:testDebugUnitTest
```

包含统计计算、剧集进度、分类映射、小组件轮换、批量状态等单元测试。

## 说明

应用使用 TMDb 公开 API 获取影视信息，需要在 `TmdbApi.kt` 中配置 API Key。首次启动会填充示例数据。