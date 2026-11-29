# JCraft: Eyes of Ender — Superior 26.3 Edition (Fabric)

Recriação completa e aprimorada do **JCraft (JoJo's Bizarre Adventure)** para o **Minecraft Java Edition 26.3 (Fabric / Java 25)**, preservando **100% do conteúdo original** e elevando combate, mira pela crosshair, gravidade direcional, shaders RenderPearl 26.3, arte final, segurança Dedicated-Server e interface para o padrão nativo da 26.3.

---

## Destaques da Edição 26.3 ("Superior Edition")

### 1. Combate, Mira pela Crosshair & Game Feel
- **Mira Real pela Crosshair & Quebra do Bloco Mais Próximo**: Todos os golpes corpo a corpo (`AbstractSimpleAttack`), a *Mining Barrage* agachada (`MainBarrageAttack`) e o *Star Breaker* (`BlockBreakingAttack`) usam raycast direto a partir dos olhos e direção exata de mira:
  - Quebra sempre o bloco mais próximo sob a crosshair (sem furar árvores para quebrar o chão atrás delas e sem quebrar o piso sob os pés ao socar o ar).
  - Golpes corpo a corpo respeitam oclusão de paredes/blocos sólidos, garantem acertos à queima-roupa na crosshair e posicionam shockwaves e rajadas de vento na face atingida.
- **Física Cinética no Tempo Parado**: Projéteis disparados durante o *Time Stop* percorrem ~1.8 blocos, desaceleram até ficarem suspensos no ar com faíscas cinéticas (`ゴ`), acumulam **+25% de momento** e disparam juntos ao retomar o tempo.
- **Micro-Hitstop Configurável (`ENABLE_HITSTOP`)**: Congelamento de impacto seguro (1–4 ticks em golpes pesados/ultimates `>= 6.0` de dano, sem atrapalhar barrages e sem nunca sobrescrever *Time Stop* ativo).
- **Smart Combat Input Buffer (6 Ticks)** + **Combos Determinísticos de Hamon** (`HamonMoveStep`) + **Atributo Transiente `ATTACK_SPEED`** (sem spam de Mining Fatigue no usuário).
- **IA Tática de Stands e NPCs**: Estado neutro consciente de contexto (*whiff-punish*, *pushblock*, flanqueamento) e raycast de colisor na largura do corpo para quebrar cercas/vidros automaticamente com Barrage.
- **Resync Suave no Made in Heaven**: Aceleração real do relógio do Overworld com interpolação cúbica *ease-out* ao encerrar a habilidade.

### 2. Gravidade Direcional C-Moon & Apresentação Visual RenderPearl 26.3
- **Gravidade Direcional Real (6 direções)**: Hitbox, posição dos olhos, câmera rotacionada, dano de queda direcional, step-up em paredes/tetos e sincronização total de `GravityChangerConfig` via `JServerConfig`.
- **4 Shaders Nativos RenderPearl 26.3 (`#version 330` / `std140`)**: `za_warudo`, `time_erase`, `bites_the_dust` e `color_shift`.
- **SkyBoxes Nativos (`SkyBoxManager` + `SkyRendererMixin`)**: Céu dimensional estrelado no *Time Erase* (King Crimson) e rastros celestes/ecos de sol e lua no *Made in Heaven*.
- **Arte Final Dedicada**: 88 ícones 18×18 exclusivos, 28 poses distintas de usuário de Stand, corona emissiva de dupla passagem em *The Sun*, armaduras em `SpecUserMob` e texturas humanoides 64×32 para máscaras/chapéus.

### 3. Origin — O Stand Emblemático da Edição 26.3 (`OriginEntity` & Arsenal Origin)
- **30º Stand Jogável e Modular**: O **Origin** conta com **6 visuais exclusivos** (*Default Obsidiana*, *Crimson Eclipse*, *Astral Void*, *Sovereign Eclipse*, *Absolute Abyss* e *Celestial Divinity*), disco dedicado por skin e camada emissiva dinâmica (`OriginGlowLayer`).
- **Translucidez Dinâmica em 1ª Pessoa & Animações AAA**:
  - Translucidez espectral automática em 1ª pessoa durante combate (estilo *Star Platinum* e Stands nativos) com fading suave também na `OriginGlowLayer`.
  - **MainBarrageAttack + Smear-Frames (~0.92s, 300+ keyframes)**: 6 braços fantasmas com estalo de escala/smear-frame, asas abertas em leque, anéis contrarrotativos 4× e ondulação de manto + partículas `ド` e cancelamento instantâneo ao soltar `B`.
  - **21 Clipes AzureLib com Curvas Easing & Ossos Secundários**: `summon`, `idle`, `block`, `light`, `light_followup`, `heavy`, `uppercut`, `special1`, `special2`, `grab`, `grab_hit`, `time_stop`, `ultimate`, `utility`, `overwrite`, `itemthrow_charge`, `itemthrow`, etc., com movimento real em asas, manto, ombreiras, coroa e núcleo.
  - **Pacote de Áudio em Camadas (12 `.ogg` 44.1 kHz)** + **Moveset & VFX Dinâmicos**: inclui `LIGHT_FOLLOWUP` (combo M1 → M1), `GRAVITY_SLAM` (Heavy agachado em área), VFX próprios por estado e onomatopeias (`ド`/`ゴ`) sincronizadas com a cor da Skin ou Chroma RGB.
- **Arsenal Origin (`K` ou Roda Radial `Y`)**:
  - **Estúdio 3D + Forja Chroma RGB**: Preview 3D interativo 360° com prévia rápida das animações (*Summon*, *Barrage*, *Heavy*, *T.Stop*, *Grab*) e mistura RGB livre em tempo real.
  - **Catálogo Dinâmico Unificado**: Suporta habilidades icônicas de todo o elenco via interfaces de capacidade (`Time Stop`, `Time Erase`, `Time Accel`, `Overwrite`, `Flight`, `Inhale`, `IIronCapable` do Metallica, `IPoisonCapsuleCapable` do Purple Haze, `IIceLanceCapable` do Horus, `IRevolverCapable` do D4C, além de `KQGrabAttack`, `BTDDetonateAttack`, `RageAttack`, `SpeedSliceAttack` e `MeteorShowerAttack`).
  - **Perfis, Códigos de Build & 5 Sinergias Passivas**: 4 slots de perfil nomeáveis livremente + botões **Copiar Build / Colar Build** (`ORIGIN1:...`) e 5 sinergias que escalam dano melee, `hitMove` de grabs, `finisher`, projéteis reais (`+12%` *Artilharia Astral* / `+8%` *Harmonia Onipotente*) e recargas.
  - **Balanceamento Competitivo (`PvP/Survival`)**: Trava anti-exploit em combate, recarga ativa ou golpe em execução, prevenção de skills duplicadas, recarga compartilhada de Ultimates (`CooldownType.STAND_ULTIMATE`) e limite configurável `ORIGIN_MAX_ULTIMATES`.

### 4. Conteúdo Completo & Balanceamento
- **30 Stands Jogáveis e Obtíveis** (38 definições no registro), incluindo **Origin**, **Crazy Diamond** (obtível via Flecha Stand, restauração de blocos, cura de aliados em Co-op, *Wall Breaker* e *Bearing Snap*) e **Chariot Requiem** (evolução exclusiva de *Silver Chariot + Flecha Requiem* com *Somnolence*, *Soul Swap*, contra-ataque *Stand Rebellion*, *Requiem Dominion* e *Shadow Step*).
- **5 Specs** (*Brawler*, *Anubis*, *Vampire*, *Hamon*, *Ranger*), **8 Evoluções**, **298+ Movesets** data-driven, dimensão *AU* e trocas data-driven da 26.3.
- **Todas as Opções de Servidor Expostas**: `CMOON_UTIL_DURATION`, `CMOON_ULT_RANGE`, `MIH_ACCELERATE_TICKS`, `SHA_SEARCH_RADIUS`, `USE_FOOLISH_SAND`, `UNIVERSAL_ABILITIES`, `SPTW_IGNITE_CAMPFIRES`, `ENABLE_HITSTOP`, `ORIGIN_FREE_BINDS`, `ORIGIN_MAX_ULTIMATES`, `RESET_GRAVITY_ON_RESPAWN` e `VOID_DAMAGE_ABOVE_WORLD`.
- **Voo Condicional Balanceado em Survival**: Voo permitido apenas durante *Time Stop* ativo ou voo do *Gold Experience Requiem* / *Origin*, com revogação segura ao término.

### 5. UI, HUD, Roda Radial & Visuais de Combate
- **Barra de Habilidades Escalável (`hudScale` 0.75x–1.50x)**: Destaque em tempo real do golpe ativo, micro-indicadores `↓` (agachado) e `↑` (aéreo) para variantes desbloqueadas, ícones dinâmicos para os 9 binds do Origin, pílulas de contagem e respeito automático a `UNIVERSAL_ABILITIES`.
- **Afterimages Translúcidos com Pose Congelada (`AuraAfterimageManager`)**: Ecos espectrais congelam a pose exata do instante do *Dash*, *Time Skip* ou golpe pesado com fade translúcido real na cor da aura/Chroma + runas de solo.
- **Roda Radial Dinâmica (`Y`)**: Cabeçalho com o Stand equipado, nomes reais das skins, marcação da skin ativa (`✓`), atalho para o Arsenal Origin, animação suave e atalhos `1–8` + `G`.
- **Enciclopédia & Guia de Stands (`StandGuideScreen`)**: Consulta de todos os 30 Stands obtíveis (`◀ ▶`), prós/contras, variantes, `WINDUP`, `Armor`, `Unblockable`, evoluções e progressão.
- **Tradução Completa EN-US & PT-BR** com paridade 1:1 de chaves.

---

## Atalhos Principais Padrão

| Tecla | Ação |
| :---: | :--- |
| `N` | Invocar / Recolher Stand |
| `R` | Heavy Attack |
| `B` | Barrage (segurar; soltar cancela instantaneamente) |
| `H` | Ultimate / Time Stop (pressione novamente para retomar o tempo cedo) |
| `V` / `G` / `M` | Specials 1, 2 e 3 |
| `J` | Utility / Mobilidade |
| `LALT` | Cooldown Cancel |
| `X` | Dash Universal |
| `Z` | Visão de Precisão 5x (Segurar) |
| `P` | JoJo Pose Taunt |
| `O` | Modo Piloto Universal (câmera e voo 3D no Stand até 36m) |
| `Y` | Roda Radial Rápida JoJo (Skins, Pose, Piloto, Arsenal, HUD, Guia e Configurações) |
| `K` | **Arsenal Origin** (Estúdio 3D, Binds, Chroma RGB, Perfis & Build Codes) |

---

## Instalação

1. Instale o **Minecraft Java Edition 26.3** com **Fabric Loader `>= 0.18.0`** (Java 25+).
2. Escolha um JAR em [GitHub Releases](https://github.com/Zeulmeister/MOD-26.3/releases). O JAR **standalone** inclui a Fabric API e as demais bibliotecas. O JAR **`-slim.jar`** usa a Fabric API do modpack e inclui as demais bibliotecas. Para o slim, instale a Fabric API compatível com Minecraft 26.3.
3. Coloque apenas a variante escolhida na pasta `.minecraft/mods/`. Use a mesma versão do JCraft no cliente e no servidor.

---

## Compilando, Validando e Documentação Técnica

Requer **JDK 25+** (testado com OpenJDK 26.0.1 / Temurin 25):

```powershell
# Compila, roda o JUnit 5 e o portão ASM de servidor dedicado e gera o standalone em build/libs
.\gradlew.bat clean build

# Gera o slim em build/libs com a mesma versão
.\gradlew.bat jar -Pslim=true

# Compila, verifica :verifyMod, copia para a raiz (e instâncias opcionais) e valida SHA-256
.\gradlew.bat deployMod "-Pjcraft.deploy.targets=C:\caminho\mods\jcraft-fabric-26.3.jar"
```

Documentação adicional:
- [ARCHITECTURE.md](ARCHITECTURE.md) — arquitetura de pacotes, isolamento Dedicated-Server e pipelines.
- [CHANGELOG.md](CHANGELOG.md) — histórico detalhado de alterações da edição `2.0.0+26.3`.
- [HANDOFF.md](HANDOFF.md) — estado atual, comandos de build/teste e próximos passos para continuidade.
