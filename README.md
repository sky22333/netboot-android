# 系统启动助手（NetBoot）

简体中文 | [English](README.en.md)

让已获 Root 权限的 Android 手机提供 **PXE 网络启动**或**只读 USB 启动盘**，
并支持微软官方 Windows ISO 下载、本地镜像导入。

## 使用前提

> 临时root工具 [GhostLock-App](https://github.com/YuKongA/ghostlock-app/blob/main/README_ZH.md) ， [DirtyFrag](https://github.com/mitschud/DirtyFrag)

- Android 8.0 及以上，已在 Root 管理器中授权本应用使用 `su`。
- PXE：手机和电脑接入同一局域网，网络允许设备互访；电脑支持网络启动。
- USB：使用数据线连接电脑

## PXE 网络启动

1. 打开「PXE」，选择无线网络接口。通常默认使用 **ProxyDHCP**即可，完整DHCP仅用于高级用户。
2. 启动文件留空即可按电脑架构自动选择，也可导入文件并自定义 iPXE 脚本。
3. 点击「启动 PXE」，在电脑启动菜单中选择网络启动；用完在应用中停止服务。

## 镜像与 USB 启动盘

1. 在「镜像」页下载或导入 ISO，等待状态变为「可用」。
2. 用数据线连接电脑，点击镜像的 USB 图标并选择「启用」。需要制作时会显示进度。
3. 在电脑启动菜单中选择手机提供的只读磁盘或光驱。
4. 用完先在应用中「停止 USB 启动」，停止后再拔线。

使用期间请勿切换 USB 模式，文件传输和 USB 调试可能暂时断开。

### 功能提示

1：携带 Windows 驱动
点击镜像的「携带驱动」图标，选择包含完整 INF 驱动包的 ZIP 或文件夹，即可将驱动加入 Windows／WinPE USB 启动介质，无需电脑联网。
Windows 安装程序可自动发现，也可通过「加载驱动」浏览 `$WinPEDriver$` 文件夹；独立 WinPE 需手动加载。

2：PXE启动
默认菜单需要联网获取安装资源。`镜像`页的 ISO 不会自动作为安装源，这里只给USB启动使用。

如需作为ipxe下载源，需将iso文件添加到`pxe`页里的`启动文件`中，这里添加的文件会自动暴露为http访问和tftp访问，用于自定义ipxe脚本的用户，修改运行配置后需保存并重启服务。

3：IPXE脚本可直接远程下载并启动iso格式的pe镜像，可通过此功能安装pe系统，然后在pe里下载系统镜像，然后完成分区和系统安装。

```
#!ipxe
sanboot https://example.com/firpe.iso
```

4：支持`.img`格式的完整磁盘映像，需要明确指定为硬盘模式
```
#!ipxe
sanboot --drive 0x80 https://example.com/openwrt-combined.img
```

5：链式加载我提供的win11无人值守自动安装脚本
```
#!ipxe
chain https://cdn.jsdmirror.com/gh/sky22333/netboot@main/scripts/embed-wininst.ipxe
```

6：更多用法请参考ipxe文档，本项目里提供的ipxe固件来自我的另一个仓库[netboot](https://github.com/sky22333/netboot/blob/main/.github/workflows/build-boot.yml)，可复现构建或自行修改。

## 预览

<div style="display:inline-block">
<img src=".github/image/demo1.jpg" alt="demo1" width="230">
<img src=".github/image/demo2.jpg" alt="demo2" width="230">
<img src=".github/image/demo3.jpg" alt="demo2" width="230">
</div>

---

## 关于
- 开发规范见 [AGENTS.md](AGENTS.md)
- 第三方许可见 [NOTICES.md](NOTICES.md)
- 欢迎PR，需遵守PR规范
