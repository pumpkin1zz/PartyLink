---
layout: home

hero:
  name: PartyLink
  text: Developer Documentation
  tagline: Servers send the numbers; clients decide how to draw them. Integrate party queries, custom resource bars, and sub-unit HUDs with minimal boilerplate.
  image:
    src: /logo.png
    alt: PartyLink Logo
  actions:
    - theme: brand
      text: Minecraft 26.1.2 Docs
      link: /en/26.1.2/getting-started
    - theme: alt
      text: Minecraft 1.21.1 Docs
      link: /en/1.21.1/getting-started
    - theme: alt
      text: Porting & API Reference
      link: /en/porting

features:
  - title: Party Queries & Events
    details: Check party membership and read member vitals on the server, or listen to creation, join, leave, leader change, and disband events.
  - title: Unlimited Custom Resource Bars
    details: Anchor mana, stamina, or thirst bars above or below any existing bar. Draw them as solid bars, vanilla-style icon strips, or custom renderers — and even override built-in bars.
  - title: Open Sub-Unit HUD API
    details: Display any entity or logical companion beneath its owner without requiring vanilla taming. Leave the portrait unset to render an automatic mob face portrait, with separate revivable and non-revivable death behavior.
  - title: Works Without Client Code
    details: Register a resource bar or mount an entity on the server only, and PartyLink draws it automatically with a default solid bar and mob portrait. Add a client renderer only when you want custom visuals.
---

## In-Game Preview

| Anchored Mana Strip + Sub-Units (Mob & Sprite Portraits) | Client Order Override + Revivable Dead Row | Custom Portrait Renderer + Armor Bar Override |
| :---: | :---: | :---: |
| ![Anchored custom bar and sub-units](/images/hud-anchored-and-units.png) | ![Client bar order override and revivable dead row](/images/hud-revivable-dead.png) | ![Custom portrait renderer and built-in armor override](/images/hud-custom-portrait-and-override.png) |
