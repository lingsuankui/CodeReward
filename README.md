# CodeReward - 礼包兑换码系统

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.16--1.21-green)](https://minecraft.net)
[![Paper](https://img.shields.io/badge/Paper-1.20%2B-blue)](https://papermc.io)
[![Folia](https://img.shields.io/badge/Folia-Supported-purple)](https://papermc.io/software/folia)

一个基于 Bukkit/Spigot/Paper/Folia 的 Minecraft 服务器礼包兑换码系统。

## 功能特性

- **8位数字兑换码** - 随机生成，安全可靠
- **永久保存** - 兑换码保存在 `codes.json` 中，服务器重启不丢失
- **一键复制** - 管理员点击兑换码即可复制到剪贴板
- **查看列表** - `/code list` 查看所有未使用的兑换码
- **灵活奖励** - 支持物品、金币(Vault)、自定义指令
- **权限控制** - 只有 OP 才能生成和管理兑换码
- **Tab补全** - 命令自动补全，方便操作

## 安装

1. 下载最新 [Release](https://github.com/lingsuankui/CodeReward/releases)
2. 放入 `plugins` 文件夹
3. 重启服务器
4. 可选：安装 [Vault](https://www.spigotmc.org/resources/vault.34315/) 开启金币奖励

## 命令

| 命令 | 说明 | 权限 |
|------|------|------|
| `/code get [数量]` | 生成兑换码 (1-50个) | OP |
| `/code list` | 查看所有未使用兑换码 | OP |
| `/code reload` | 重载配置文件 | OP |
| `/code <8位数字>` | 兑换礼包 | 所有玩家 |

## 配置文件

### `config.yml`

```yaml
# Vault 经济系统（默认关闭）
vault:
  enabled: false

# 兑换码前缀
code_prefix: "&e兑换码: &6"

reward:
  # 金币奖励
  money:
    enabled: false
    amount: 100.0

  # 物品奖励
  items:
    enabled: true
    material: "DIAMOND"
    amount: 5
    display_name: "钻石"

  # 额外指令
  commands:
    enabled: false
    list:
      - "say %player% 兑换了礼包！"

  success_message: "&a恭喜你成功兑换了礼包！"