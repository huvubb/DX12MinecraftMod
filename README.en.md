# DX12MinecraftMod

[![Build](https://github.com/huvubb/DX12MinecraftMod/actions/workflows/build.yml/badge.svg)](https://github.com/huvubb/DX12MinecraftMod/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

An experimental **DirectX 12 rendering backend for Minecraft 1.20.1 (Fabric & Forge) and 1.19.2 (Fabric) on Windows x64**.

[中文](README.md) · [Releases](https://github.com/huvubb/DX12MinecraftMod/releases) · [Report a bug / GPU test](https://github.com/huvubb/DX12MinecraftMod/issues/new/choose)

The mod bundles [Mesa 26.2.4 D3D12](https://docs.mesa3d.org/drivers/d3d12.html) and loads it before GLFW creates the OpenGL context. Minecraft keeps its OpenGL API and mod ecosystem while Mesa translates draw calls into Direct3D 12 GPU work. Enabled automatically with real runtime verification before F3 reports DirectX 12 as active.

**Alpha software.** Verified locally on **Intel(R) UHD Graphics** (no discrete GPU) across 1.20.1 Fabric, 1.20.1 Forge, and 1.19.2 Fabric. **No performance improvement is claimed** (controlled same-world/same-coord 1.20.1 test on Intel UHD: native OpenGL ~180 FPS median vs Mesa D3D12 ~60 FPS median), and **no DLSS support is implemented yet**. Reproducible reports from NVIDIA RTX, AMD Radeon, and Intel Arc GPUs are warmly welcomed!

## Supported Versions

Download the matching regular JAR from [Releases](https://github.com/huvubb/DX12MinecraftMod/releases) and place it into your instance's `mods/` folder (do not mix with OptiFine; test on an isolated world):

| Minecraft | Loader | Release Artifact | Notes |
| --- | --- | --- | --- |
| **1.20.1** | **Fabric** | `DX12MinecraftMod-1.1.0-alpha.4-mc1.20.1.jar` | Default target, Sodium / Iris workaround included |
| **1.20.1** | **Forge** | `dx12mod-forge-1.20.1-1.1.0-alpha.4.jar` | Auto-disables Forge `EarlyDisplay`, Embeddium compatible |
| **1.19.2** | **Fabric** | `DX12MinecraftMod-1.1.0-alpha.4-mc1.19.2.jar` | Legacy 1.19.2 Fabric build |

## Install & Verify

1. Use **Windows x64**, **64-bit Java (≥17)**, and a D3D12-capable GPU/driver.
2. Drop the matching `dx12mod-*.jar` into `mods/` (remove older versions first). No extra JVM flags or manual DLL installation required.
3. Enter a world and press **F3**: look for **`D3D12 (your adapter)`** and **`Render backend: DirectX 12 (Mesa D3D12)`**.
4. **Forge 1.20.1 first launch**: Forge's `EarlyDisplay` initializes system OpenGL before mods load. The mod automatically sets `earlyWindowControl = false` in `config/fml.toml` on first launch; restart once to activate D3D12 (see [forge-1.20.1/README.md](forge-1.20.1/README.md)).

For emergency diagnosis, `-Ddx12.disable=true` cleanly falls back to native OpenGL (`GL device:` in F3). Extracted drivers live under `.dx12mod/` inside the game directory and never touch system drivers or Java.

![Verified D3D12 renderer in a Minecraft world](docs/images/dx12-world.png)

## Repository Layout

- `src/` — Fabric mod source (supports `-PmcVersion=1.20.1` default and `-PmcVersion=1.19.2`)
- `forge-1.20.1/` — Standalone Minecraft 1.20.1 Forge subproject (ModLauncher 10 + MixinPlugin)
- `docs/` — [Shaders](docs/SHADERS.md), [Troubleshooting](docs/TROUBLESHOOTING.md), [Architecture](docs/ARCHITECTURE.md), [Roadmap](docs/ROADMAP.md)
- `experimental/` — Archived legacy JNI capture prototype (excluded from releases)

## Build & Check

```powershell
# Minecraft 1.20.1 Fabric (default)
.\gradlew.bat build backendCheck backendDisabledCheck

# Minecraft 1.19.2 Fabric
.\gradlew.bat build -PmcVersion=1.19.2

# Minecraft 1.20.1 Forge
Set-Location forge-1.20.1
.\gradlew.bat build backendCheck backendDisabledCheck
```

Project code is MIT licensed. Mesa is redistributed unmodified with its own licenses and [pinned provenance](src/main/resources/natives/windows-x86_64/mesa-26.2.4/THIRD_PARTY_NOTICES.txt). Not affiliated with Mojang, Microsoft, or Mesa.
