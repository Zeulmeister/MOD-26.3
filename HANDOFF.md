# HANDOFF — Estado Atual do Projeto JCraft 26.3

Documento de transição para que qualquer nova sessão ou colaborador consiga compilar, testar, implantar e continuar exatamente de onde o desenvolvimento parou.

---

## 1. Localização Real do Repositório & Política de Diretórios

- **Repositório ativo do mod 26.3 (Git + Gradle):**
  `C:\Users\gabri\.gemini\antigravity\brain\b5d81fa6-4c6c-483c-a12d-b7f43598a87d\scratch\mod263`
  - Remote `origin`: `https://github.com/Zeulmeister/MOD-26.3.git`
  - Branch ativa: `main` (último commit de código antes da doc: `49ba1ed`)
  - **Possui `build.gradle`, `settings.gradle`, `gradle.properties`, `gradlew.bat` e `.git` na raiz.**
- **Diretório legado de referência (NÃO MODIFICAR):**
  `f:\Downloads\MOD-main\MOD-main`
  - Mantido estritamente intacto como referência/backup original (não contém `.git` nem `build.gradle` padrão na raiz — apenas dump descompactado/legado 1.20.1/26.3).
- **Instâncias de destino usadas para deploy do `.jar` final:**
  - Raiz do repo: `C:\Users\gabri\.gemini\antigravity\brain\b5d81fa6-4c6c-483c-a12d-b7f43598a87d\scratch\mod263\jcraft-fabric-26.3.jar`
  - CurseForge `JOJO`: `C:\Users\gabri\curseforge\minecraft\Instances\JOJO\mods\jcraft-fabric-26.3.jar`
  - CurseForge `TESTE`: `C:\Users\gabri\curseforge\minecraft\Instances\TESTE\mods\jcraft-fabric-26.3.jar`
  - Servidor de teste local: `C:\Users\gabri\.gemini\antigravity\brain\b5d81fa6-4c6c-483c-a12d-b7f43598a87d\scratch\servertest\mods\jcraft-fabric-26.3.jar`

---

## 2. O Que Já Foi Implementado e Verificado

### Funcionalidades Concluídas
1. **Base Superior 26.3 completa (`e8003e7` → `41540e0`)**: 30 Stands jogáveis, 5 Specs, 8 evoluções, 298+ movesets JSON, shaders RenderPearl `#version 330 std140`, SkyBoxes nativos, gravidade direcional 6-eixos C-Moon, física cinética no *Time Stop*, HUD/Roda Radial/Stand Guide e paridade total `en_us`/`pt_br`.
2. **Origin Stand & Arsenal (`4fe3706`, `3d269a6`, `760989f`)**:
   - Arsenal 3D (`K`), Forja Chroma RGB, 4 perfis + `ORIGIN1:` build codes, 5 sinergias, 6 skins, 9 interfaces de capacidade cross-stand e travas PvP/Survival.
   - Barrage AAA (`MainBarrageAttack` + 6 braços fantasmas/smear-frames + asas + anéis contrarrotativos + manto + cancelamento ao soltar `B`), 21 clipes AzureLib com curvas easing e ossos secundários, 12 `.ogg` 44.1 kHz em camadas, `LIGHT_FOLLOWUP` + `GRAVITY_SLAM`, VFX dedicados por estado, sincronização Chroma das onomatopeias (`ド`/`ゴ`) e translucidez espectral em 1ª pessoa (`OriginRenderer` + `OriginGlowLayer`).
3. **Correção Global de Mira pela Crosshair & Quebra de Blocos (`49ba1ed`)**:
   - `AbstractSimpleAttack`: raycast direto dos olhos/crosshair para o bloco mais próximo (`getAimOrigin`, `getAimDirection`, `raycastAimedBlock`), line-of-sight corpo a corpo contra blocos sólidos (`hasMeleeLineOfSight`), acertos à queima-roupa pela crosshair (`addCrosshairAimedTargets` para ataques não-AoE) e VFX de impacto na face do bloco.
   - `MainBarrageAttack`: Mining Barrage agachado minera exclusivamente o bloco mais próximo sob a mira, sem atravessar árvores nem quebrar o chão atrás.
   - `BlockBreakingAttack`: Star Breaker / Wall Breaker só quebra o plano frontal `3x3` desobstruído e ignora misses no ar.

### Bateria de Testes Executada no Código Atual (`49ba1ed`)
| Verificação | Resultado Observado | Observações |
| :--- | :--- | :--- |
| `:verifyMod` (`JCraft263ValidationTest`) | **4550 / 4550 PASS** | Inclui assets, JSONs, Mixins, isolamento Dedicated-Server via ASM e bytecode checks da mira/Origin. |
| `runServer` (`AllStandsRuntimeDiagnostic`) | **167 / 167 PASS (`FAILED=0`)** | Testa 30 Stands, MIH clock, gravidade C-Moon, `SlavedTo`, Hitstop, Crazy Diamond, Chariot Requiem, Origin e **Fase 6 (6.1–6.5)** de mira na crosshair/não-penetração de árvores e paredes. |
| `runClient` (`ClientVisualDiagnostic`) | **83 / 83 PASS (`FAILED=0`)** | Valida cliente gráfico real MC 26.3, shaders, SkyBoxes, UI do Arsenal Origin, poses, 1ª pessoa do Origin e screenshots visuais. |
| `deployMod` | **SHA-256 idêntico em 4 destinos** | `3BD705952A10E20B177B709839EBD08A9564CEB8ED0ED2FD0C1639A6955A9902` nos arquivos `JOJO`, `TESTE`, `servertest` e raiz de `mod263`. |

---

## 3. Comandos Exatos de Build, Teste e Deploy (Windows / PowerShell 5.1)

> **Importante:** Sempre definir `JAVA_HOME` e `-Dorg.gradle.java.home` para o **JDK 26** (`C:\Users\gabri\.jdks\openjdk-26.0.1`) e usar `; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }` no lugar de `&&` em PowerShell 5.1. Executar dentro de `C:\Users\gabri\.gemini\antigravity\brain\b5d81fa6-4c6c-483c-a12d-b7f43598a87d\scratch\mod263`.

### Configurar ambiente na sessão PowerShell
```powershell
$env:JAVA_HOME = 'C:\Users\gabri\.jdks\openjdk-26.0.1'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Set-Location 'C:\Users\gabri\.gemini\antigravity\brain\b5d81fa6-4c6c-483c-a12d-b7f43598a87d\scratch\mod263'
```

### Compilar e rodar validação offline (`:verifyMod`)
```powershell
.\gradlew.bat verifyMod "-Dorg.gradle.java.home=C:/Users/gabri/.jdks/openjdk-26.0.1"
```

### Empacotar `.jar` final e implantar nas instâncias (`JOJO`, `TESTE`, `servertest` + raiz)
```powershell
.\gradlew.bat deployMod "-Pjcraft.deploy.targets=C:\Users\gabri\curseforge\minecraft\Instances\JOJO\mods\jcraft-fabric-26.3.jar;C:\Users\gabri\curseforge\minecraft\Instances\TESTE\mods\jcraft-fabric-26.3.jar;C:\Users\gabri\.gemini\antigravity\brain\b5d81fa6-4c6c-483c-a12d-b7f43598a87d\scratch\servertest\mods\jcraft-fabric-26.3.jar" "-Dorg.gradle.java.home=C:/Users/gabri/.jdks/openjdk-26.0.1"
```
*(Ou `.\gradlew.bat clean build "-Dorg.gradle.java.home=C:/Users/gabri/.jdks/openjdk-26.0.1"` — o artefato reproduzível é gerado em `build/libs/jcraft-fabric-26.3-2.0.0+26.3.jar`.)*

### Testes ao vivo no Minecraft 26.3
```powershell
# Servidor dedicado headless (30 Stands, física/gravidade, Origin & Fase 6 de mira pela crosshair)
.\gradlew.bat runServer "-Djcraft.selftest.allstands=true" "-Dorg.gradle.java.home=C:/Users/gabri/.jdks/openjdk-26.0.1" --args="nogui"

# Cliente gráfico real 26.3 (shaders RenderPearl, renders, HUD, Origin 1ª pessoa & screenshots)
.\gradlew.bat runClient "-Dorg.gradle.java.home=C:/Users/gabri/.jdks/openjdk-26.0.1" "-Djcraft.selftest.client=true"
```

*(Nota técnica: no `runServer`, se for usar `AllStandsRuntimeDiagnostic`, ele agora faz `world.setChunkForced(...)` nos chunks da arena `(1..5, 1..5)` automaticamente.)*

---

## 4. Pendências Atuais & Bugs Conhecidos

- **Nenhum bloqueador ou falha aberta** nos suites executados (`:verifyMod`, `AllStandsRuntimeDiagnostic`, `ClientVisualDiagnostic`).
- **Pendências / verificações ainda não re-executadas após o commit `49ba1ed`:**
  1. Os diagnósticos secundários `-Djcraft.selftest.sptw=true` (`SptwRuntimeDiagnostic`) e `-Djcraft.selftest.nonstand=true` (`NonStandRuntimeDiagnostic`) não foram re-executados após a correção de mira (`49ba1ed`) nem possuem propriedades de passthrough no `server { ... }` de `build.gradle` (apenas `jcraft.selftest.allstands` foi adicionado até agora).
  2. **Playtest manual do usuário** em jogo real (instâncias `JOJO` / `TESTE`): validar in-game a nova sensação de mira pela crosshair em árvores, mobs à queima-roupa, Mining Barrage e translucidez do Origin em 1ª pessoa.
  3. **Ambiente Windows / Pasta `run/`**: ao rodar `runServer`/`runClient`, arquivos gerados em `run/` e `logs/` permanecem locais (já ignorados no `.gitignore`). Nota também que `jcraft-fabric-26.3.jar` na raiz é mantido versionado propositalmente no repo para download direto (`.jar` único).

---

## 5. Próximos Passos Planejados

1. **Coletar feedback do playtest in-game** nas instâncias `JOJO` / `TESTE` sobre:
   - Quebra de blocos pela crosshair (ajustar `getBlockBreakReach()` ou regra de splash se necessário).
   - Oclusão corpo a corpo em estruturas com vãos (escadas/lajes/folhas) e combate PvP com o Origin.
2. **(Opcional) Estender `build.gradle` `loom.runs.server`** para repassar também `-Djcraft.selftest.sptw` e `-Djcraft.selftest.nonstand`, e re-executar ambas as suítes junto ao `AllStandsRuntimeDiagnostic`.
3. **(Opcional) Evoluções futuras de gameplay** caso solicitadas pelo usuário (ex.: preset competitivo oficial dedicado no `OriginSkillCatalog`, polimento adicional de outros Stands clássicos no mesmo nível AAA do Origin, ou empacotamento de release GitHub via `gh`/tag `v2.0.0+26.3`).
