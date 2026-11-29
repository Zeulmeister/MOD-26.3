# Changelog — JCraft: Eyes of Ender (Edição 26.3 / `2.0.0+26.3`)

Todas as principais evoluções e correções implementadas na edição **Superior 26.3** para **Minecraft Java Edition 26.3 (Fabric / Java 25)**.

---

## 2026-11-29 — Socos e barragem de mineração em área (Fabric 26.3)

- Os socos de todos os Stands que usam a quebra comum aplicam a força do golpe ao bloco na mira e a até três vizinhos visíveis. Eles formam um quadrado 2×2 na face atingida. O canto mais próximo da mira define quais vizinhos entram na área. Cada bloco recebe dano conforme sua dureza.
- A barragem de mineração também pode quebrar esse quadrado. Ela calcula a visibilidade antes de remover o primeiro bloco e verifica o limite de dureza em cada posição. O Star Breaker mantém sua área própria de 3×3.
- **Para voltar na instância JOJO**, feche o Minecraft e copie o arquivo de antes do teste de `backups/jcraft/pre-socos-2x2-D7BBF733/jcraft-fabric-26.3.jar` para `mods/jcraft-fabric-26.3.jar`, substituindo o atual. Os caminhos são relativos à pasta da instância. A troca de JAR vale para os próximos golpes. Para restaurar terreno já quebrado, use um backup do mundo.
- **Para voltar no código**, a revisão imediatamente anterior é `9764596`. Para desfazer só esta atualização em uma branch compartilhada, use `git revert <commit-da-correção>` com o hash do commit que adicionou esta entrada.
- SHA-256 do JAR de teste publicado e instalado em JOJO: `3299D1A25B0897F7F2240DE0F53449F282C33B9AA076923AB428DEC003C84E59`.

## `[2.0.0+26.3]` — Atualizado até o commit `49ba1ed` (2026-11-28)

### Mira pela Crosshair, Quebra de Blocos & Oclusão (`49ba1ed`)
- **Mira exata no bloco mais próximo (`AbstractSimpleAttack`)**:
  - Substituída a quebra por `betweenClosedStream` no centro deslocado da hitbox por raycast real a partir dos olhos do usuário/Stand remoto (`getAimOrigin`, `getAimDirection`, `raycastAimedBlock` com suporte à gravidade direcional e fallback `COLLIDER -> OUTLINE`).
  - Slams largos (`hitboxSize >= 2.2f`) aplicam dano reduzido apenas em vizinhos frontais na mesma face e dentro da linha de visão, sem nunca atravessar para o chão/blocos atrás do alvo.
  - Golpes corpo a corpo agora filtram alvos completamente ocluídos por blocos sólidos (`hasMeleeLineOfSight`), garantem detecção de alvos desobstruídos diretamente na crosshair à queima-roupa (`addCrosshairAimedTargets`), e posicionam shockwaves e rajadas de ar na face atingida.
- **Mining Barrage precisa (`MainBarrageAttack`)**: removido o loop cego `d = 1.0..4.5` que destruía `centerPos`, `above` e `below` atrás de árvores; agora minera apenas o bloco mais próximo na mira (`raycastAimedBlock(..., 4.5)`), evitando dupla quebra no mesmo tick via `shouldUseSimpleBlockBreakage()`.
- **Star Breaker / Wall Breaker (`BlockBreakingAttack`)**: corrigido para usar apenas o plano frontal `3x3` desobstruído ao redor do bloco atingido e ignorar misses no ar (evitando arrancar o chão sob os pés do jogador).
- **Testes automatizados adicionados**: inspeção bytecode em `JCraft263ValidationTest` e 5 testes ao vivo (Fase 6 de mira/oclusão) em `AllStandsRuntimeDiagnostic`.

### Origin — Translucidez em 1ª Pessoa & Acabamento Visual (`760989f`)
- Adicionada translucidez espectral dinâmica em 1ª pessoa em combate no `OriginRenderer` e propagação correta de alpha translúcido na camada emissiva `OriginGlowLayer` (alinhada aos demais Stands do mod como *Star Platinum*).
- Distâncias de golpe do Origin (`move_distance`) calibradas em `0.85f–1.0f` para ativação consistente da translucidez em 1ª pessoa e registradas verificações em `JCraft263ValidationTest` e `ClientVisualDiagnostic`.

### Origin — Pacote AAA Completo: Barrage, 21 Animações, 12 Áudios & VFX Dinâmicos (`3d269a6`)
- **Etapa 1 (Barrage Estilo Star Platinum)**: `OriginEntity.BARRAGE` e `eclipse_barrage.json` migrados para `MainBarrageAttack` (`withShockwaves()`, `withHoldable()`, cancelamento instantâneo + corte de som ao soltar `B`, partículas `ド`, *Mining Barrage* agachado e 30 ticks de stun). Animação `barrage` reescrita (`~0.92s`, `300+` keyframes) com 6 braços fantasmas + smear-frames (`[0,0,0] → [1,1,2.0] → [1,1,1.4] → [0,0,0]`), abertura de asas em leque, aceleração 4× contrarrotativa dos anéis e ondulação do manto.
- **Etapa 2 (21 Animações Principais)**: Todas as animações principais (`summon`, `idle`, `block`, `light`, `light_followup`, `heavy`, `uppercut`, `special1`, `special2`, `grab`, `grab_hit`, `time_stop`, `ultimate`, `utility`, `overwrite`, `itemthrow_charge`, `itemthrow`, etc.) refeitas com curvas AzureLib (`easeOutBack`, `easeOutExpo`, `easeInOutSine`, `easeInBack`) e movimento real em ossos secundários (`wing_*`, `cloak_*`, `pauldron_*`, `crown_halo`, `chest_core`).
- **Etapa 3 (Áudio em Camadas 44.1 kHz)**: Pacote expandido de 5 para 12 sons `.ogg` dedicados (`origin_summon`, `origin_desummon`, `origin_barrage`, `origin_heavy`, `origin_ult`, `origin_bind`, `origin_light`, `origin_special1`, `origin_special2`, `origin_grab`, `origin_grab_hit`, `origin_counter`) registrados em `JSoundRegistry`, `sounds.json` e legendas EN/PT-BR.
- **Etapa 4 (Profundidade de Moveset & VFX)**: Adicionados `LIGHT_FOLLOWUP` (combo M1 → M1) e `GRAVITY_SLAM` (Heavy agachado em área), VFX dedicados por estado no `OriginEntity.tick()` e sincronização das onomatopeias (`ド`/`ゴ`) no `JoJoOnomatopoeiaRenderer` com a cor da Skin ou Chroma RGB do Origin.
- **Etapa 5 (Showcase & Verificação)**: Cobertura completa no `:verifyMod` e capturas ao vivo em 26.3 (`ClientVisualDiagnostic`).

### Origin Stand, Arsenal 3D, Sinergias & Polimento Visual/Sonoro (`4fe3706`)
- Introduzido o **30º Stand jogável (Origin)** com 6 skins, discos de Stand, Arsenal Origin (`K`), Estúdio 3D + Forja Chroma RGB, 4 perfis salváveis, códigos compartilháveis `ORIGIN1:...`, 5 sinergias passivas, travas PvP/Survival e 9 interfaces de capacidade (`ITimeEraseCapable`, `ITimeAccelCapable`, `IOverwriteCapable`, `IFlightCapable`, `IInhaleCapable`, `IIronCapable`, `IPoisonCapsuleCapable`, `IIceLanceCapable`, `IRevolverCapable`).
- Adicionados ecos translúcidos com pose congelada (`AuraAfterimageManager`), `CombatImpactEffects` (camera shake amortecido/impact flash), círculos rúnicos no solo e camadas emissivas cirúrgicas nos Stands icônicos.

### Arquitetura, Engenharia, Conteúdo, Gravidade & Port para 26.3 (`e8003e7` → `41540e0`)
- Port integral do JCraft para **Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25** com build determinístico (Jar-in-Jar, SHA-256 reproduzível e zero avisos em `-Xlint:removal`).
- Adicionados **Crazy Diamond**, **Chariot Requiem** (+ Flecha Requiem), física cinética no *Time Stop*, *Micro-Hitstop*, buffer de 6 ticks, gravidade direcional 6-eixos do C-Moon unificada com `JServerConfig`, 4 shaders RenderPearl `#version 330 std140`, SkyBoxes nativos e enciclopédia `StandGuideScreen` / Roda Radial `Y`.
- Portão ASM automático de isolamento Dedicated-Server (`:verifyMod`) garantindo 0 vazamentos de classes client no código comum/servidor, além de diagnósticos ao vivo (`AllStandsRuntimeDiagnostic`, `SptwRuntimeDiagnostic`, `NonStandRuntimeDiagnostic`, `ClientVisualDiagnostic`).
