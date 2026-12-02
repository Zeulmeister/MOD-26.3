# Changelog — JCraft: Eyes of Ender (Edição 26.3 / `2.0.0+26.3`)

Todas as principais evoluções e correções implementadas na edição **Superior 26.3** para **Minecraft Java Edition 26.3 (Fabric / Java 25)**.

---

## 2026-12-02 — Origin Hardcore: Suspensão no Time Stop, Visibilidade 1ª Pessoa/Piloto, Alerta 36m & Arsenal Confirmado

- **Suspensão no Ar na Preparação do Time Stop (`OriginEntity`, `LivingEntityMixin`, `LocalPlayerMixin`, `ConditionalFlightHandler`, `JCraft`, `ClientPacketHandler`)**: ao disparar *Decreto Soberano* no ar (inclusive imediatamente após *Salto Abissal*), `TS_WINDUP_AIR_HOLD` zera a gravidade e a velocidade vertical descendente durante os 24 ticks de preparação sem travar o movimento horizontal, entregando voo (`mayfly`/`flying`) imediato e sem queda na transição do Time Stop.
- **Visibilidade em 1ª Pessoa para Heavy e Especiais + Piloto em Túnel (`OriginRenderer`, `OriginGlowLayer`, `StandEntityRenderer`, `OriginEntity`, `JCraftClient`)**: `isLocalFirstPersonAttack` oculta torso, peito, cabeça, coroa, anéis, asas e capa fora da mira durante Heavy e Especiais preservando os braços animados; no modo Piloto, `isLocalPilotCamera` aplica transparência progressiva quando a câmera encosta em paredes.
- **Alerta de Dano no Piloto Audível na Câmera (`StandRemoteControlHandler`, `JoJoAnimeHudRenderer`)**: o alerta sonoro usa `SimpleSoundInstance` em `SoundSource.PLAYERS` com `Attenuation.NONE` e `relative = true`, e o aviso visual no HUD permanece contínuo com borda vermelha pulsante enquanto `dangerTicks > 0`.
- **Fila do Arsenal com Bloqueio de Combate e Confirmação S2C (`OriginLoadoutFeedbackPacket`, `OriginLoadoutPacket`, `OriginPendingLoadoutManager`, `OriginArsenalScreen`, `JServerEvents`, `JEventsRegistry`)**: o servidor sincroniza o estado de combate (`tickCombatLockSync`) e envia confirmação/rejeição explícita (`jcraft:origin_fb`); a fila aguarda o fim das recargas e do combate (*"aguardando fim do combate"*) e aplica a troca uma única vez após confirmação do servidor.
- **Verificação & Deploy**:
  - `.\gradlew.bat test`: **35/35** testes aprovados (`C2SPacketTest`: 5, `ComponentSerializationTest`: 4, `JCraft263ValidationTest`: 26).
  - Verificação ao vivo em Hardcore/Difícil/Sobrevivência (`HardcoreAuditProbe`): fuga nos fossos de 7 blocos (`maxDrop=0,00`, pouso em `hp=20.0`) e 24 blocos (`y=129,92` no windup, travessia e pouso sem fogo/dano em `hp=20.0`), Heavy/Especial/Piloto em túnel 3×3 com Creeper visível, alerta a `34,60m` ativo no `SoundManager` e aplicação única no Arsenal após expiração do combate.
  - JAR atualizado na raiz (`jcraft-fabric-26.3.jar`) e na instância `JOJO` do CurseForge — SHA-256: `3A877A052EDD36BDBBE316CB57042FD51D15EF057526C932602B759D813EF821`.

## 2026-12-01 (Rev. 2) — Origin Hardcore UX: Barrage 1ª Pessoa Real, Salto Abissal → Time Stop, Config & Arsenal

- **Visibilidade Real da Barrage em 1ª Pessoa (`OriginRenderer`, `OriginGlowLayer`)**: corrigido o bypass por `invokespecial` da AzureLib 4.1.8 sobrescrevendo `renderRecursively` e `boneRenderOverride` em `OriginRenderer.OriginModelRenderer`. Na câmera em 1ª pessoa do dono, o tronco, peito, cabeça, capa, asas e anéis dorsais deixam de obstruir a mira enquanto os 6 punhos laterais permanecem nítidos enquadrando as bordas da tela (`FIRST_PERSON_BARRAGE_ARM_ALPHA = 0.70f`, glow `0.80f`), preservando 100% do visual completo em 3ª pessoa.
- **Salto Abissal sem Trava na Ultimate (`TimeSkipMove`, `abyssal_warp.json`, `OriginEntity`)**: adicionada a opção `applyUltCooldownLock` (`apply_ult_cooldown_lock`, padrão `true`) desativada apenas no *Salto Abissal* do Origin (`UTILITY`), liberando o uso imediato da Parada Temporal logo após o teleporte enquanto todos os outros Stands mantêm a trava de 3s.
- **Duração do Parar Tempo Configurável do Origin (`JServerConfig.ORIGIN_TIME_STOP_DURATION`, `sovereign_decree.json`)**: nova opção `origin_time_stop_duration` (padrão `100` ticks / `5s`, mínimo `0`) exposta na configuração do servidor (`/jconfig` + traduções EN/PT-BR).
- **Arsenal Origin com Recarga Detalhada e Fila Automática (`OriginPendingLoadoutManager`, `OriginArsenalScreen`, `JCraftClient`)**: exibe no rodapé qual habilidade está bloqueando a edição e quantos segundos faltam em tempo real, além de agendar trocas de slots, presets, reset, importação de build e perfis para aplicação automática assim que a recarga termina.
- **Verificação & Deploy**:
  - `.\gradlew.bat test build`: **34/34** testes JUnit/ASM aprovados (incluindo isolamento Dedicated Server).
  - `ClientVisualDiagnostic` ao vivo no Minecraft 26.3: **92/92** verificações aprovadas (`FAILED=0`), incluindo captura em 1ª e 3ª pessoa mirando em `Husk`, encadeamento imediato *Salto Abissal* → *Decreto Soberano* (`STAND_ULTIMATE == 0` após o salto) e teste dinâmico de `ORIGIN_TIME_STOP_DURATION = 160` (`tsTime = 156`).
  - JAR publicado na raiz (`jcraft-fabric-26.3.jar`) e na instância `JOJO` do CurseForge — SHA-256: `128D616970BDC212237376D222C6C6FE8A20E2E3EA099D45BCBA91FAB3A542F2`.

## 2026-12-01 — Polimento do Modo Piloto, Animações Emprestadas do Origin, Estúdio 3D, 1ª Pessoa & HUD (`2.0.0+26.3`)

### Modo Piloto (Correções de Desync, Hitbox, Mira 3D & Ultimates)
- **Reconciliação Servidor → Cliente (`StandPilotSyncPacket`)**: adicionado pacote S2C (`jcraft:stnd_psync`) com janela de tolerância (`pilotTeleportGraceTicks`) em `StandRotationPacket` e `StandEntity` para eliminar dessincronizações após colisões, limite de alcance (`setPos` em vez de `setPosRaw` em `StandEntity.tick()`) e teleportes de habilidades (`TimeSkipMove`, `TimeStrikeAttack`, `AbstractChargeAttack`).
- **Mira 3D Vertical (`StandEntity.getAimLookAngle`)**: `AbstractSimpleAttack`, `TimeSkipMove`, `InhaleAttack`, `HGEntity` e `RemoteStandInteractPacket` agora usam pitch e yaw completos no Modo Piloto, evitando golpes e interações disparados apenas na horizontal.
- **Correções de Golpes, Ult e Câmera em Piloto**:
  - `TimeEraseMove` restaura `noPhysics` e `refreshDimensions()` do usuário ao encerrar o Time Erase.
  - `AbstractCounterAttack` preserva `isRemote()` ao sair do estado livre e executa `whiff(...)` no Modo Piloto.
  - `InhaleAttack` passa a usar `getEyePosition()` e `getAimLookAngle()` em vez de `getFreePos()`.
  - `LocalPlayerMixin` bloqueia o duplo-toque em Espaço durante *Time Stop* em Modo Piloto; `StandRemoteControlHandler` suaviza a interpolação inicial da câmera e `JClientUtils` usa o pitch do Stand remoto.

### Origin — Animações Dinâmicas de Habilidades Emprestadas
- **Troca Automática por Skill (`OriginSkillCatalog`, `OriginEntity`, `OriginRenderer`)**:
  - Golpes ativos equipados de qualquer um dos **23 Stands humanoides** compatíveis (`HUMANOID_ANIM_STANDS`) reproduzem o clipe original do Stand de origem via `OriginAnimator` + `AzBakedAnimationCache` (com fallback seguro e pré-visualização no Estúdio).
  - Preservadas as animações exclusivas do Origin para **`idle`**, **`block`** e **`barrage` (6 braços fantasmas)**.
  - Durante animações emprestadas, os 6 ossos `barrage_*` são ocultados e os ossos exclusivos do Origin (`wing_*`, `cloak_*`, `void_ring_*`, `crown_halo`, `pauldron_*`, `chest_core`, `back_core`) recebem animação procedural.
  - Adicionados os ossos localizadores `bipedHandRight` e `bipedHandLeft` em `origin.geo.json`.

### Correções Críticas de Estúdio 3D, 1ª Pessoa, HUD, Áudio & Conquistas
- **Estúdio 3D sem Crash (`OriginArsenalScreen`, `AbstractEntityRenderer`)**: `ensurePreviewEntity()` atribui ID válido à entidade de prévia (`PREVIEW_ENTITY_ID`) e `HandItemsRenderLayer.itemStackForBone(...)` retorna `null` para `ItemStack.EMPTY`, evitando `IllegalStateException: Tried to access entity ID before ID assignment`.
- **Visibilidade em 1ª Pessoa na Barrage e Combate (`OriginRenderer`, `OriginGlowLayer`, `OriginEntity`, `MainBarrageAttack`)**: oculta ossos centrais/dorsais obstrutivos e anéis na visão local do dono durante Barrage/combate, desloca os braços da Barrage para as bordas da tela, reduz emissivo/poeira central e move faíscas e partículas `DO` para as laterais sem alterar 3ª pessoa, Modo Piloto ou Estúdio.
- **HUD de Habilidades (`JCraftAbilityHud`)**: `ResolvedSlot` agora separa `cooldownType` (recarga real via `MoveMap.Entry` e `OriginEntity.resolveBoundCooldownType`) de `keybindType`, corrigindo slots remapeados (como Ultimate em outro slot) e exibindo o **9º slot (`TOSS`)** do Origin em grade `5×2`.
- **Áudio Direcionado da Barrage (`AbstractBarrageAttack`, `MainBarrageAttack`, `JSpec`)**: removido o corte global de `SoundSource.PLAYERS` e o override duplicado; o cancelamento e o choque de Barrages param apenas os sons vinculados/específicos da própria Barrage, e `JSpec.cancelMove` passa a chamar `setCurrentMove(null)`.
- **Conquistas de Colecionador**: *Roundabout* (`obtain_all_stands.json`) atualizada para **30/30 Stands** obtíveis (`origin`, `crazy_diamond` e `chariot_requiem` incluídos) e *Legado* (`obtain_all_specs.json`) atualizada para **5/5 Specs** (`ranger` incluído).

### Verificação
- Suíte automatizada completa executada com JDK 26 (`.\gradlew.bat test build`): **34/34 testes passando** (`C2SPacketTest`: 5, `ComponentSerializationTest`: 4, `JCraft263ValidationTest`: 25, incluindo `verifyDedicatedServerIsolation`).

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
