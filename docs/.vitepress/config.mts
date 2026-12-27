import { defineConfig } from 'vitepress'

export default defineConfig({
  base: '/PartyLink/',
  cleanUrls: true,
  lastUpdated: false,
  head: [
    ['link', { rel: 'icon', type: 'image/png', href: '/PartyLink/logo.png' }]
  ],

  themeConfig: {
    logo: '/logo.png',
    socialLinks: [
      { icon: 'github', link: 'https://github.com/pumpkin1zz/PartyLink' }
    ],
    search: {
      provider: 'local',
      options: {
        locales: {
          root: {
            translations: {
              button: {
                buttonText: '搜索文档',
                buttonAriaLabel: '搜索文档'
              },
              modal: {
                displayDetails: '显示详细列表',
                resetButtonTitle: '清除查询条件',
                backButtonTitle: '关闭搜索',
                noResultsText: '未找到相关内容',
                footer: {
                  selectText: '选择',
                  navigateText: '切换',
                  closeText: '关闭'
                }
              }
            }
          }
        }
      }
    }
  },

  locales: {
    root: {
      label: '简体中文',
      lang: 'zh-CN',
      title: 'PartyLink',
      description: 'Minecraft NeoForge 组队模组 PartyLink 开发者接口文档',
      themeConfig: {
        nav: [
          { text: '首页', link: '/' },
          {
            text: 'MC 版本',
            items: [
              { text: 'Minecraft 26.1.2（NeoForge）', link: '/26.1.2/getting-started' },
              { text: 'Minecraft 1.21.1（NeoForge）', link: '/1.21.1/getting-started' }
            ]
          },
          { text: '版本对照与速查', link: '/porting' }
        ],
        sidebar: {
          '/26.1.2/': [
            {
              text: 'Minecraft 26.1.2（Java 25）',
              items: [
                { text: '快速接入与软依赖', link: '/26.1.2/getting-started' },
                { text: '队伍查询与事件', link: '/26.1.2/party-and-events' },
                { text: '资源条、渲染与头像', link: '/26.1.2/bars-and-rendering' },
                { text: '附属单位 HUD', link: '/26.1.2/sub-units' }
              ]
            },
            {
              text: '其他参考',
              items: [
                { text: '版本对照与 API 速查', link: '/porting' },
                { text: '切换到 1.21.1 文档', link: '/1.21.1/getting-started' }
              ]
            }
          ],
          '/1.21.1/': [
            {
              text: 'Minecraft 1.21.1（Java 21）',
              items: [
                { text: '快速接入与软依赖', link: '/1.21.1/getting-started' },
                { text: '队伍查询与事件', link: '/1.21.1/party-and-events' },
                { text: '资源条、渲染与头像', link: '/1.21.1/bars-and-rendering' },
                { text: '附属单位 HUD', link: '/1.21.1/sub-units' }
              ]
            },
            {
              text: '其他参考',
              items: [
                { text: '版本对照与 API 速查', link: '/porting' },
                { text: '切换到 26.1.2 文档', link: '/26.1.2/getting-started' }
              ]
            }
          ],
          '/': [
            {
              text: '版本入口',
              items: [
                { text: 'Minecraft 26.1.2 文档', link: '/26.1.2/getting-started' },
                { text: 'Minecraft 1.21.1 文档', link: '/1.21.1/getting-started' },
                { text: '版本对照与 API 速查', link: '/porting' }
              ]
            }
          ]
        },
        outline: { label: '本页目录' },
        docFooter: { prev: '上一页', next: '下一页' },
        returnToTopLabel: '回到顶部',
        sidebarMenuLabel: '目录',
        darkModeSwitchLabel: '外观',
        langMenuLabel: '切换语言',
        footer: {
          message: '基于 MIT 协议开源',
          copyright: 'Copyright © pumpkin1zz · PartyLink'
        }
      }
    },

    en: {
      label: 'English',
      lang: 'en-US',
      title: 'PartyLink',
      description: 'Developer API documentation for PartyLink on Minecraft NeoForge',
      themeConfig: {
        nav: [
          { text: 'Home', link: '/en/' },
          {
            text: 'MC Version',
            items: [
              { text: 'Minecraft 26.1.2 (NeoForge)', link: '/en/26.1.2/getting-started' },
              { text: 'Minecraft 1.21.1 (NeoForge)', link: '/en/1.21.1/getting-started' }
            ]
          },
          { text: 'Porting & Reference', link: '/en/porting' }
        ],
        sidebar: {
          '/en/26.1.2/': [
            {
              text: 'Minecraft 26.1.2 (Java 25)',
              items: [
                { text: 'Getting Started', link: '/en/26.1.2/getting-started' },
                { text: 'Party Queries & Events', link: '/en/26.1.2/party-and-events' },
                { text: 'Resource Bars & Portraits', link: '/en/26.1.2/bars-and-rendering' },
                { text: 'Sub-Unit HUD', link: '/en/26.1.2/sub-units' }
              ]
            },
            {
              text: 'Reference',
              items: [
                { text: 'Porting & API Reference', link: '/en/porting' },
                { text: 'Switch to 1.21.1 Docs', link: '/en/1.21.1/getting-started' }
              ]
            }
          ],
          '/en/1.21.1/': [
            {
              text: 'Minecraft 1.21.1 (Java 21)',
              items: [
                { text: 'Getting Started', link: '/en/1.21.1/getting-started' },
                { text: 'Party Queries & Events', link: '/en/1.21.1/party-and-events' },
                { text: 'Resource Bars & Portraits', link: '/en/1.21.1/bars-and-rendering' },
                { text: 'Sub-Unit HUD', link: '/en/1.21.1/sub-units' }
              ]
            },
            {
              text: 'Reference',
              items: [
                { text: 'Porting & API Reference', link: '/en/porting' },
                { text: 'Switch to 26.1.2 Docs', link: '/en/26.1.2/getting-started' }
              ]
            }
          ],
          '/en/': [
            {
              text: 'Versions',
              items: [
                { text: 'Minecraft 26.1.2 Docs', link: '/en/26.1.2/getting-started' },
                { text: 'Minecraft 1.21.1 Docs', link: '/en/1.21.1/getting-started' },
                { text: 'Porting & API Reference', link: '/en/porting' }
              ]
            }
          ]
        },
        footer: {
          message: 'Released under the MIT License',
          copyright: 'Copyright © pumpkin1zz · PartyLink'
        }
      }
    }
  }
})
