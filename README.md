# DX12MinecraftMod

[![Build](https://github.com/huvubb/DX12MinecraftMod/actions/workflows/build.yml/badge.svg)](https://github.com/huvubb/DX12MinecraftMod/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

**Minecraft 1.20.1（Fabric & Forge）与 1.19.2（Fabric）Windows x64 实验性 DirectX 12 渲染后端模组。**

通过内置的 [Mesa 26.2.4 D3D12](https://docs.mesa3d.org/drivers/d3d12.html) 转换层，将游戏原生 OpenGL 调用转换为 Direct3D 12 GPU 硬件绘制。默认启用，驱动随 JAR 内置，启动时自动解压、校验并加载；游戏保留原有 OpenGL 接口与模组生态。

当前为 **alpha 实验版**：已在无独显的纯 **Intel(R) UHD Graphics**（i7-13620H）上通过 1.20.1 Fabric、1.20.1 Forge 与 1.19.2 Fabric 实机进世界与 F3 后端核验，并修复了 Sodium / Iris 下的原生内存增长与 GUI 缩放黑屏问题。**本实验尚未证明性能提升**（纯核显同坐标 8 区块无光影实测：原生 OpenGL 中位约 180 FPS，Mesa D3D12 中位约 60 FPS），也**尚未包含任何 DLSS 实现**。欢迎拥有 NVIDIA RTX / AMD / Intel 独显的玩家实测并反馈兼容性与帧率数据！

[English](README.en.md) · [下载最新实验版](https://github.com/huvubb/DX12MinecraftMod/releases) · [反馈问题 / 显卡实测](https://github.com/huvubb/DX12MinecraftMod/issues/new/choose) · [参与开发](CONTRIBUTING.md)

## 支持版本与下载

前往 [Releases](https://github.com/huvubb/DX12MinecraftMod/releases) 按你的游戏版本与加载器下载对应普通模组 JAR（`-sources.jar` 为源码包）：

| Minecraft 版本 | 加载器 | 发行包文件名 | 说明 |
| --- | --- | --- | --- |
| **1.20.1** | **Fabric** | `DX12MinecraftMod-1.1.0-alpha.4-mc1.20.1.jar` | 推荐生电/养老版本，兼容 Sodium / Iris |
| **1.20.1** | **Forge** | `dx12mod-forge-1.20.1-1.1.0-alpha.4.jar` | 自动处理 `fml.toml` EarlyDisplay，兼容 Embeddium |
| **1.19.2** | **Fabric** | `DX12MinecraftMod-1.1.0-alpha.4-mc1.19.2.jar` | 经典 1.19.2 Fabric 长期维护构建 |

> ⚠️ **注意**：请新建独立测试实例与测试存档，**不要与 OptiFine 同时安装**；升级时请先移除旧版 `dx12mod` JAR。

## 安装与验货

1. 环境要求：**Windows 10/11 64 位**、**64 位 Java（≥17）**、支持 DirectX 12 的显卡与驱动。
2. 将对应版本的 `dx12mod-*.jar` 放入实例的 `mods/` 目录，无需额外启动参数或手动放置 DLL。
3. 正常启动进入世界后按 **F3**，右侧显示 **`D3D12 (你的显卡名)`** 与 **`Render backend: DirectX 12 (Mesa D3D12)`** 即表示 D3D12 后端已真正生效。
4. **Forge 1.20.1 首次启动提示**：由于 Forge 默认的 `EarlyDisplay` 会在模组加载前抢先初始化系统 OpenGL，本模组在检测到 `earlyWindowControl = true` 时会自动将其写入 `config/fml.toml` 为 `false`，重启一次游戏即可自动切换至 DirectX 12（详见 [forge-1.20.1/README.md](forge-1.20.1/README.md)）。

紧急排查时可添加 JVM 参数 `-Ddx12.disable=true` 临时回退到系统原生 OpenGL（此时 F3 显示 `GL device:` 与 `DX12 disabled`）。驱动仅释放至游戏目录 `.dx12mod/`，绝不修改系统显卡驱动或 Java 环境。

![世界中的真实 D3D12 渲染器与 F3 状态](docs/images/dx12-world.png)

## 仓库结构

```text
DX12MinecraftMod/
├── src/                  # Fabric 主工程源码（支持 -PmcVersion=1.20.1 / 1.19.2）
├── forge-1.20.1/         # Minecraft 1.20.1 Forge 独立子工程（ModLauncher 10 + MixinPlugin）
├── docs/                 # 架构说明、光影/内存分析、故障排查与路线图
├── experimental/         # 历史 JNI 捕获原型归档（不参与构建与发布）
└── tools/                # 辅助脚本与校验工具
```

[Iris 光影与内存问题](docs/SHADERS.md) · [日志与排查](docs/TROUBLESHOOTING.md) · [架构与来源](docs/ARCHITECTURE.md) · [路线图](docs/ROADMAP.md)

## 本地构建与验证

安装 64 位 JDK 17 与 JDK 21：

```powershell
# 1. 构建 Minecraft 1.20.1 Fabric（默认）
.\gradlew.bat build backendCheck backendDisabledCheck

# 2. 构建 Minecraft 1.19.2 Fabric
.\gradlew.bat build -PmcVersion=1.19.2

# 3. 构建 Minecraft 1.20.1 Forge
Set-Location forge-1.20.1
.\gradlew.bat build backendCheck backendDisabledCheck
```

构建产物分别位于 `build/libs/` 与 `forge-1.20.1/build/libs/`，无需 CMake、Visual Studio 或本地 C++ 编译环境。内置固定的 Mesa 26.2.4 二进制、校验哈希与许可证见 [第三方说明](src/main/resources/natives/windows-x86_64/mesa-26.2.4/THIRD_PARTY_NOTICES.txt)。

项目代码采用 [MIT 许可证](LICENSE)，Mesa 及组件遵循各自开源许可证。本项目与 Mojang、Microsoft 或 Mesa 无任何官方关联。
