# 安卓离线课程播放器架构调研

> 本文保留早期选型调研。最终功能、排序规则、系统播放器实现和安装入口以 [随课使用说明](../README.md) 为准。实际版本保留所有文件，不进行去重。

## 选型结论

建议新建原生 Android 项目，用 **Kotlin + Compose + Media3 ExoPlayer + Room + SAF**。Media3 负责播放，应用自己管理课程目录、学习顺序、每集进度和继续学习入口。首版用一个 app 模块，按功能分包，前台播放，退出播放页保存并暂停。先用目标手机验证解码和续播，再决定是否需要其他内核。

## 《新概念1》实测

在电脑端只读遍历指定目录，用 ffprobe 获取所有文件的音视频流及容器时长，对同大小的文件计算 SHA-256。未修改源文件。统计按文件内容区分，未逐帧解码，也未判断不同编码的视频是否讲授相同内容。

| 项目 | 结果 | 对设计的影响 |
| --- | --- | --- |
| 文件结构 | 73 个子目录，导学课和 72 个双课号章节，覆盖 Lesson 1–144 | 一册为一门课程，文件夹为章节，一个独立视频为一集 |
| 原始文件 | 452 个 MP4，约 14.15 GiB | 手机上的课程目录只需授权读取，无需再复制进应用私有空间 |
| 视频与音频 | 全部为 1280×720、H.264 Main/High、AAC-LC | 优先用系统解码，真机覆盖两种 Profile 和 2 倍速 |
| 内容相同的副本 | 19 份，约 0.59 GiB，合计约 2 小时 33 分 | 同一章节折叠副本，保留全部文件定位信息，避免连播重复 |
| 折叠后 | **433 集，约 64 小时 33 分钟** | 导学课 1 集，72 章各 6 集。课程总数按逻辑分集统计 |

副本分布在 Lesson 005–6、009–10、049–50、055–56、097–98，各有 2、6、3、3、5 份。另有 **9 个带 (1) 的文件没有同名原件**，不能用后缀判断副本。

## 开源项目怎么选

| 项目 | 可借鉴之处 | 在本项目中的定位 |
| --- | --- | --- |
| [AndroidX Media3](https://github.com/androidx/media) | Android 官方开源播放库，Apache-2.0，支持队列、定位、倍速和事件监听 | 直接依赖。调研时[稳定版为 1.11.1](https://developer.android.com/jetpack/androidx/releases/media3)，Media3 组件统一版本 |
| [Next Player](https://github.com/anilbeesetti/nextplayer) | Kotlin、Compose、Media3、Room，仓库标注 GPL-3.0 | 优先参考媒体列表、播放界面和交互。课程模型独立设计 |
| [Just (Video) Player](https://github.com/moneytoo/Player) | 轻量 ExoPlayer 播放器 | 参考播放控制和手势 |
| [VLC Android / LibVLC](https://github.com/videolan/vlc-android#libvlc) | VLC 应用与可嵌入的 LibVLC 播放库，格式覆盖广 | 若将来有大量特殊格式在目标机上播放失败，再用实际样本评估 native 库成本 |

完整播放器的二次开发能复用现成界面，但仍要改造课程分组、排序、统计和续播。当前样本格式统一，直接使用播放库更容易控制依赖和权限。ExoPlayer 默认依赖设备解码能力，详见[格式支持](https://developer.android.com/media/media3/exoplayer/supported-formats)和[平台编解码说明](https://developer.android.com/media/platform/supported-formats)。

## 用户打开应用时看到什么

以下为示例状态，学习顺序是建议值，可调整。

```text
新概念 1              已看完 3  ·  学习中 1  ·  未开始 429
继续学习   Lesson 1–2 / 课文讲解   01:12 / 02:38   1.25×

✓ 导学课                                            1/1
▼ Lesson 001–2  Excuse me!                          2/6
    ✓ 预习
    ✓ 单词讲解
    ▶ 课文讲解                         已看至 01:12
    ○ 语法讲解 · 一般疑问句
    ○ Lesson 2 单词句型讲解
    ○ 知识拓展
› Lesson 003–4  Sorry, sir                          0/6
```

首页给每门课一个“继续学习”入口。默认冷启动直接恢复最近一次未完成的播放，提供关闭自动播放的选项。播放页有可展开的章节列表、上一集、下一集、进度条和倍速。当前课程结束后显示已完成，保留复习入口。

## 应用结构

```text
Compose 课程列表 / 章节详情 / 播放页
                ↓ 用户操作             ↑ StateFlow
ViewModel + 课程仓库 + 播放协调器
    ├─ SAF 扫描器 → 课程排序与副本识别 → Room
    ├─ Room → 分集、可用文件、断点 → Media3 ExoPlayer
    └─ 播放事件 → 串行保存进度与继续学习位置 → Room
```

- UI 用 [Compose 与 Media3 UI](https://developer.android.com/media/media3/ui/compose)。播放协调器持有一个播放器实例，横竖屏切换保留会话，列表行只显示文本和进度。离开播放场景及时释放解码资源。
- [Room](https://developer.android.com/training/data-storage/room) 存储课程和进度。列表从数据库观察变化，冷启动先显示缓存。DataStore 只保存默认倍速、自动续播等偏好。
- 首版无需服务端、账号、广告、会员、统计 SDK 或后台播放服务。检查发布包合并后的 Manifest，移除 INTERNET 和不必要的存储权限。只开放本机课程入口，使用系统选择器的 EXTRA_LOCAL_ONLY 提示并在飞行模式验证可读性。若要求进度也完全留在本机，应在[备份规则](https://developer.android.com/identity/data/autobackup)中排除云备份，后续可加手动导出。

### 目录导入与重新扫描

1. 先把电脑上的“新概念1”完整复制到手机本地，例如 Movies/课程/新概念1，保留子目录。手机离线时无法直接读取 Windows D 盘路径。
2. 用 [ACTION_OPEN_DOCUMENT_TREE](https://developer.android.com/training/data-storage/shared/documents-files) 选择具体课程文件夹，持久化读取授权。Android 11 及以上避开受限制的存储根目录、Download 根目录等。无需全盘权限。
3. 选择后立即在 IO 协程中通过 DocumentsContract 和 ContentResolver 分目录查询文档 ID、文件名、MIME、大小和修改时间。先展示目录，时长和副本校验分批补齐，避免启动时读取全部视频内容。播放中的视频优先，延后耗时扫描。
4. 重开课程时后台增量核对，也支持手动刷新。用提供方 authority 和 documentId 匹配已知文件，路径只作辅助。完整扫描成功后才标记缺失，撤权、SD 卡拔出或中途中断时保留进度，提示重新授权。文件移动后标识可能改变，优先用已核实的内容匹配恢复，无法确认时让用户选择。
5. 同章、同大小的视频作为候选，后台比较完整内容摘要，确认一致后才折叠，始终保留实际文件。若两条记录都已有学习历史则保留历史并提示处理。不同课程和章节的同名文件默认独立。

### 学习顺序

通用模式按目录和文件名中的数字自然排序，支持手动调整并保存顺序。“新概念”专用规则只在匹配目录结构时启用。按章节起始课号排序，导学课优先。章内建议按预习 → 奇数课单词 → 课文 → 语法 → 偶数课练习 → 知识拓展。此顺序是产品建议，未经授课方确认。

对样本核对后，72 个双课号章节都能分到上述 6 个位置。要先识别预习与知识拓展，再识别单独的偶数课号。例如 Lesson8单词讲解 和 Lesson132课文句型讲解 都属于偶数课，不能只匹配“单词句型讲解”。清理显示名中的分享尾缀和多余空格即可，保留原名和文件。无法识别的内容排到章末，允许调整。

### 最小数据模型

| 表 | 主要字段 | 约束与用途 |
| --- | --- | --- |
| Course | id, treeUri, title, resumeEpisodeId, lastActiveAt | 每门课独立记录继续学习入口，按最后活跃时间找最近课程 |
| Chapter | id, courseId, title, sortKey | 目录顺序可调整 |
| Episode | id, chapterId, title, sortKey, durationMs | 首次导入生成稳定的逻辑 ID，重扫保留 |
| EpisodeFile | episodeId, authority, documentId, uri, size, modified, digest, available | 一集可对应多个可用副本。文件标识在同一课程内去重 |
| Progress | episodeId 主键, positionMs, completedAt, updatedAt | 每集最多一个当前断点。已完成标记与复习位置分开 |

未开始为无播放记录，学习中为已实际播放且未完成，已看完为有完成标记。首次加载和预缓冲不计学习。按 Episode 聚合，避免连接多个文件后重复计数。重扫只更新目录和文件信息，不以删表再导入的方式重建。

### 续播与切集

- 将 episodeId 写入 [MediaItem.mediaId](https://developer.android.com/media/media3/exoplayer/playlists)。打开任何一集都按该 ID 取自己的毫秒断点，播放前设置起点。已完成的集主动重看默认从头开始，复习不清除完成标记。
- 播放期间建议每 5 秒采样一次，暂停、拖动结束、切集、退后台、退出时立即补存。取播放器的媒体时间，倍速播放时也能精确定位。异常终止可能损失最近一个保存周期的进度。
- 保存时固定采样当下的分集 ID 和位置，串行写入，并在同一事务维护课程继续学习入口。手动切集先保存旧集，再按新集自己的位置启动。不可在异步回调中使用已切换的当前 ID 回写旧位置。
- 首版可由协调器逐集装载，处理[播放结束事件](https://developer.android.com/media/media3/exoplayer/listening-to-player-events)后标记完成、更新下一集入口，再读取下一集断点自动播放。手动跳至下一集不标完成。若改用整队列，要区分自动跨集和手动切换，队列的 STATE_ENDED 只在末尾触发。
- 倍速建议 0.75、1、1.25、1.5、1.75、2 倍，使用 [Player.setPlaybackSpeed](https://github.com/androidx/media/blob/release/libraries/common/src/main/java/androidx/media3/common/Player.java)，切集沿用选择。解码失败提示具体文件，可跳过，保留原进度。

## 首版验证顺序

1. **先做真机播放与断点实验。** 用同一章的 A、B 两集分别停在 01:12 和 00:20，反复切换，退出并重启，确认两集位置独立，最近课程入口正确。检查 1×、1.5×、2× 的声音、画面同步和拖动响应。
2. **整册导入。** 在飞行模式选择目录，检查 73 个章节、452 个文件、433 个逻辑分集、19 份副本。反复刷新总数不变，所有只有 (1) 版本的文件仍可播放。
3. **连播与统计。** 检查自然播完、手动跳过、下一集已有断点、跨章节、最后一集、已完成后重看。三种状态数量之和始终等于逻辑分集总数。
4. **恢复与容错。** 横竖屏、锁屏、强制结束后重启、目录撤权、重新授权、丢失文件、同名跨课程和扫描中断均不应串写进度。卸载或清除应用数据会丢失本地记录，若需长期保留可优先补充本地导出与恢复。
