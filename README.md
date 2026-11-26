# 聚映 Joying

聚映（Joying）是一款竖屏体验优先的安卓影视聚合客户端，基于开源项目
[TVBoxOSC](https://github.com/takagen99/TVBoxOSC)（基线提交 `258a5fe`）深度定制。
包名 `com.joying.com`，当前版本 **0.1.78**。

> 本仓库只包含客户端代码，不含任何影视资源、数据源或订阅配置。App 运行所需的
> 接口地址由使用者自行在设置中填写，本项目不提供、不托管、不分发任何内容源。

## 与原版的差异

完整清单见 [`docs/聚映-对比原版改进说明.md`](docs/聚映-对比原版改进说明.md)，主要方向：

- **竖屏主页**：首页、详情、搜索全部按竖屏单手操作重构，底栏与顶部胶囊自成体系
- **聚合搜索**：多源并发聚合（默认 73 个数据源、5 线程），左栏按源分组、右栏三列封面网格，支持单源筛选、失败源标灰
- **搜索口径统一**：普通搜索与聚合搜索共用主标题发源、季期号剥离、相关度打分与去重逻辑，切换模式结果一致
- **封面比例修正**：自定义 `JyRatioImageView` 按列宽算 3:4，避免异步测量导致的图片拉伸
- **播放器与详情**：线路横滑修复、选集面板不遮挡播放区、横竖屏切换与锁屏按钮避让
- **细节打磨**：左栏源名去 emoji 保留清晰度标记、分类条高亮不依赖焦点、返回行为统一

逐版记录见 [`docs/聚映-全版本更新记录.md`](docs/聚映-全版本更新记录.md)（0.1.0 → 0.1.78）。

## 构建

环境：JDK 17、Android SDK（`compileSdk 34` / `minSdk 21` / `targetSdk 28`）。

```bash
# 在 local.properties 里写入 sdk.dir=<你的 Android SDK 路径>
./gradlew :app:assembleArm64GenericNormalDebug
# 产物：app/build/outputs/apk/arm64GenericNormal/debug/
```

只保留 `arm64-v8a` 单一 flavor（`arm64GenericNormal`），体积约 39 MB（debug）。

## 文档

| 文档 | 内容 |
| --- | --- |
| [操作手册](docs/聚映-操作手册.md) | 安装、源配置、搜索、播放、常见问题 |
| [技术文档](docs/聚映-技术文档.md) | 工程结构、关键类、数据流、改造点 |
| [对比原版改进说明](docs/聚映-对比原版改进说明.md) | 逐项列出与 TVBoxOSC 的差异 |
| [搜索逻辑改进技术说明](docs/聚映-搜索逻辑改进技术说明.md) | 聚合搜索与普通搜索的统一口径 |
| [全版本更新记录](docs/聚映-全版本更新记录.md) | 0.1.0 → 0.1.78 全部变更 |

## 许可

本项目沿袭上游，采用 **AGPL-3.0**，见 [LICENSE](LICENSE)。二次分发须保留相同许可并公开修改后的源码。

上游版权归 [takagen99/TVBoxOSC](https://github.com/takagen99/TVBoxOSC) 及其贡献者所有；
本仓库的定制部分（`com.joying.com` 相关改动）由聚映项目维护。
