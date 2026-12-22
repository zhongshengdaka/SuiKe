# 随课 · 安卓离线目录播放器

[下载 APK](https://github.com/zhongshengdaka/SuiKe/raw/refs/heads/main/04-release/SuiKe.apk) ｜ [设计与任务清单](02-docs/superpowers/plans/2026-12-22-offline-player.md) ｜ [架构调研](02-docs/android-course-player-research.md)

支持 Android 8.0 及以上。安装包由本机测试密钥签名，仅供自用与测试。应用无网络权限、无广告、无账号。支持的媒体格式由设备系统解码器决定。建议用 MP4 / H.264 / AAC。

## 项目目录

| 目录 | 内容 |
| --- | --- |
| [01-code](01-code) | Android 应用源码、资源和清单 |
| [02-docs](02-docs) | 架构调研、设计、任务清单和运行截图 |
| [03-tests](03-tests) | JVM 测试、Android 数据库测试、模拟器脚本和视频样例生成脚本 |
| [04-release](04-release) | [已验证的 1.0 安装包](04-release/SuiKe.apk) |
| [05-deploy](05-deploy) | APK 构建、签名校验和 ADB 安装脚本 |

Git 管理以上五个目录。本机 SDK、签名密钥、测试样例和临时构建目录不会上传。

## 使用

1. 把整个课程文件夹从电脑复制到手机本地，例如 Movies/新概念1，保留原有子目录。在手机安装 SuiKe.apk。
2. 打开随课，点「添加目录」，进入课程根目录，选择「使用此文件夹」并允许读取。可以添加多个课程。系统不允许选择部分存储根目录，请选择具体子目录。
3. 在目录视图点文件夹可折叠，点「看全部」切换为所有视频平铺。根目录记第 0 层，再向下最多 5 层。各层按名称自然排序，深度优先跨目录连播。相同文件名和相同内容的不同文件均保留。不会自动按教学语义排序。
4. 点视频或「继续学习」。控制条支持进度拖动、上下集、0.5 到 2 倍速和全屏。全屏轻触画面显示控件。设置可分别关闭自动连播、后台播放、启动续播。全局默认开启三项。
5. 每行显示未观看、观看中或已看完。观看过的条目显示断点、总时长、最近观看日期时间和累计播放的实际时间。自然播完标记完成，复习保留完成标记。播放期间约每 2 秒记录进度，暂停和切集时补存，强制终止可能丢失最近几秒。
6. 顶部「重置」清空当前整门课的断点、观看时间和完成标记。文件夹右侧「⋮」或长按文件夹可只重置该子树，都需要再次确认。重置会停止范围内正在播放的视频。视频文件不受影响。
7. 添加或移走视频后点「刷新」。重新打开课程时也会扫描。权限失效请重新添加原目录。历史按目录授权 URI 与文件 URI 绑定。文件在系统中改变 URI 后可能视为新视频。移出课程保留观看记录，卸载应用或清除应用数据会删除记录。

## 构建和回归

在 Windows 上安装 PowerShell、JDK 17、Android SDK Platform 35 与 Build Tools 35.0.0。将 `JAVA_HOME` 和 `ANDROID_HOME` 指向对应安装目录。无需 Gradle。以下命令在仓库根目录执行。

```powershell
./03-tests/test.ps1
./05-deploy/build.ps1
```

构建结果写入 `04-release/build/SuiKe.apk`，保留 Git 中的已验证版本。首次构建会生成本机测试密钥 `.tooling/local-test.jks`。请妥善保存，覆盖安装需要签名一致。新电脑生成的密钥无法直接覆盖仓库中的安装包。测试签名使用默认测试密码，请勿用于生产发布。

安装到已授权的安卓设备需要 Android Platform Tools。默认安装仓库中的版本，也可以指定本机构建的 APK。多设备连接时用 `-Serial` 指定目标。

```powershell
./05-deploy/install.ps1
./05-deploy/install.ps1 -Apk ./04-release/build/SuiKe.apk -Serial emulator-5554
```

- `03-tests/CoreTest.java` 覆盖五层边界、顺序、保留副本、队列与观看状态。`test.ps1` 的可选 `-Course` 参数只用于复核 452 个视频和 73 个目录的已知样本。
- `./03-tests/fixture.ps1` 通过 FFmpeg 创建 720p 测试视频，两个同名文件分别放在根目录和 Zed。使用独立的 Android 15 模拟器，720×1520、300 dpi。将 `04-release/build/fixture/Lessons` 推送至 Movies 后用系统选择器授权。
- `python 03-tests/device.py import watch` 检查导入、播放、倍速、横屏和后台。只在上述测试目录运行 `reset`，它会清空当前目录的学习进度。
- `python 03-tests/surface.py` 在第一个测试视频暂停时检查重新连接画面不会倒退到前一关键帧。
- `./03-tests/store.ps1` 生成独立的 `04-release/build/dbtest.apk`。在测试模拟器上安装同一密钥签名的应用和测试 APK，运行 `adb shell am instrument -w cn.study.player.tests/cn.study.player.StoreTest`，检查移动后重扫、重置范围和不同播放列表的隔离。

本次验证使用模拟器与合成视频，实际手机的硬件解码、系统电池管理和文件提供方仍可能影响表现。

## 1.0 验证记录

在电脑上对原课程只读扫描得到 73 个目录、452 个视频。Android 15 模拟器使用两段 H.264/AAC 测试片和一份同名副本，系统选择器导入后有 3 集。验证了两种视图、折叠、拖动、倍速、全屏、手动切换、后台跨目录自动连播、关闭连播、强制结束后恢复、子目录及整列表重置。最后一集播放完毕且没有界面绑定时，服务退出。数据库回归覆盖文件移动后按新目录重置和不同列表隔离。

[播放界面实测截图](02-docs/screenshots/verified.png) · [初次打开截图](02-docs/screenshots/home.png)

实测安装包 SHA-256 为 `a6b660db354d20fb27b96e354dffe8e41c9b0b0d86678df226dfae219f2bbaf5`，与模拟器安装的 base.apk 一致。签名通过 v2 和 v3 校验。
