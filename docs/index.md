---
layout: home

hero:
  name: PartyLink
  text: 开发者接口文档
  tagline: 服务端传数值，客户端画样式。轻松接入队伍查询、自定义资源条与附属单位 HUD。
  image:
    src: /logo.png
    alt: PartyLink Logo
  actions:
    - theme: brand
      text: Minecraft 26.1.2 文档
      link: /26.1.2/getting-started
    - theme: alt
      text: Minecraft 1.21.1 文档
      link: /1.21.1/getting-started
    - theme: alt
      text: 版本对照与速查
      link: /porting

features:
  - title: 队伍查询与事件监听
    details: 服务端一行代码判断是否同队、读取队员血量与位置，并监听建队、入队、离队、易主和解散事件。
  - title: 无上限自定义资源条
    details: 用相对锚点把蓝条、体力条、口渴值插到任意位置；客户端可选纯色条、原版图标排或完全自绘，也能覆写内置血条和护甲条。
  - title: 开放式附属单位 HUD
    details: 无需原版驯服关系，把任意实体或逻辑随从挂到队员下方；留空头像会自动截取生物正脸当头像，并区分可复活与不可复活死亡行为。
  - title: 不写客户端也能用
    details: 只在服务端注册资源条或挂载实体，PartyLink 会自动用默认纯色条和默认生物头像画出来；想做特殊样式时再去客户端加自定义渲染器即可。
---

## 实际游戏内效果

| 锚点蓝条 + 附属单位（默认生物头像与精灵头像） | 客户端排序覆写 + 可复活阵亡单行 | 自定义紫心头像 + 覆写内置护甲条 |
| :---: | :---: | :---: |
| ![锚点自定义条与附属单位](/images/hud-anchored-and-units.png) | ![可复活阵亡单行与排序覆写](/images/hud-revivable-dead.png) | ![自定义头像与内置条覆写](/images/hud-custom-portrait-and-override.png) |
