# DX12 Renderer Mod — Minecraft 1.20.1 Forge

本目录为 `DX12MinecraftMod` 的独立 **Minecraft 1.20.1 Forge (47.3.0+)** 子工程，复用仓库根目录中同一份经过校验的 Mesa 26.2.4 D3D12 原生驱动资源（`../src/main/resources/natives/`），不重复存储二进制文件，且与根目录 Fabric 工程（Gradle 9.7.1 / Fabric Loom）完全隔离。

## 关键机制说明（Forge 1.20.1）

1. **早期驱动预加载（`Dx12MixinPlugin`）**：
   - 在 Forge 1.20.1 中，普通 `@Mod` 构造函数执行在 GLFW 窗口创建之后（太晚）。
   - 本工程通过 `dx12mod.mixins.json` 注册 `io.github.huvubb.dx12mod.Dx12MixinPlugin`（`IMixinConfigPlugin`），在 ModLauncher / Mixin 初始化阶段（`Minecraft.main` 与 `Window.<init>` 之前）即完成 Windows x64 检查、Mesa `opengl32.dll` 解压与 SHA-256 校验、`System.load` 预加载以及 `org.lwjgl.opengl.libname` 设置。
   - 针对 ModLauncher 10 的多 ClassLoader / ModuleLayer 隔离，驱动状态通过进程级系统属性（`dx12mod.driverPath`）与 Windows `GetModuleHandleW` / `GetModuleFileNameW` 模块核验同步，保证 `Dx12MixinPlugin` 与游戏层 `WindowMixin` 状态一致。

2. **Forge 1.20.1 早期加载窗口（`earlyWindowControl`）说明**：
   - Forge 1.20.1 默认启用 `earlyWindowControl = true`（`config/fml.toml`），该早期进度窗口（`DisplayWindow`）由 `ModDirTransformerDiscoverer.earlyInitialization()` 在任何 `mods/` 代码执行之前创建 GLFW/OpenGL 上下文，会抢先加载系统 `C:\Windows\System32\opengl32.dll`。
   - **首次启动自动配置**：如果 `config/fml.toml` 中 `earlyWindowControl` 仍为 `true`，模组在检测到系统 OpenGL 驱动已被抢先加载时，会**自动将 `config/fml.toml` 中的 `earlyWindowControl` 更新为 `false`** 并提示重启一次 Minecraft，再次启动即可自动进入 DirectX 12。
   - 也可在首次启动前手动在 `config/fml.toml` 中设置：
     ```toml
     earlyWindowControl = false
     ```

3. **渲染核验、F3 显示与生态兼容**：
   - `WindowMixin`：窗口创建后核验实际 `GlUtil.getRenderer()` 是否包含 `D3D12`，未通过则拒绝伪装。
   - `DebugScreenOverlayMixin`：在 F3 界面显示真实后端状态与驱动设备名（禁用 `-Ddx12.disable=true` 时显示 `GL device:`，启用时显示 `DX12 device:`）。
   - `MinecraftMixin`：拦截 `resizeDisplay`，在像素尺寸未变（如调整 GUI 缩放）时跳过无谓的主 framebuffer 重建。
   - `SodiumDrawMixin`（`@Pseudo`）：兼容 Forge 1.20.1 下的 **Embeddium / Rubidium**，在 D3D12 激活时将批量索引绘制拆分为逐次调用以规避 Mesa 26.2.4 多重绘制原生内存增长。
   - 纯客户端声明：`Dx12Mod` 注册 `IExtensionPoint.DisplayTest`（`IGNORESERVERONLY`），连接任意原版或 Forge 服务端不会触发 Mod 列表不匹配；服务端环境下自动跳过驱动加载与客户端 Mixin。

## 构建与验证

需要 **JDK 17**（Minecraft 1.20.1 + Forge 47.3.0 要求 Java 17）：

```powershell
cd forge-1.20.1
$env:JAVA_HOME = "C:\path\to\jdk-17"
.\gradlew.bat build backendDisabledCheck backendCheck --no-daemon
```

- 打包产物：`forge-1.20.1/build/libs/dx12mod-forge-1.20.1-1.1.0-alpha.4.jar`
- 临时禁用 DX12 启动参数：`-Ddx12.disable=true`
