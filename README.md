# Nyan Client v1.1 (Minecraft 1.21.11, Fabric, Java 21)

## Gerar o JAR
- GitHub: envie o conteúdo desta pasta (incluindo `.github`) para um repositório, abra Actions > build e baixe o artefato `nyan-client`.
- PC: com JDK 21 e Gradle 9.2.1, rode `gradle build`. Saída em `build/libs/` (use o JAR sem `-sources`).

Coloque o JAR e a Fabric API em `mods/`. Abra a GUI com Right Shift. **CPvP Bot: tecla B liga/desliga (parada de emergência).**

## CPvP Bot (novo na 1.1)
Liga em Bots > Ativar Bot (ou tecla B). Desligado por padrão. Pausa sozinho com qualquer tela aberta.
**Use somente em singleplayer, LAN ou servidores que permitam automação de combate.**

### Mecânicas
| Modo | Sequência |
|---|---|
| Anchor | colocar anchor ao lado do alvo → carregar com glowstone → detonar com item que não seja glowstone |
| Safe Anchor | colocar anchor → 1-2 blocos de proteção na frente (glowstone, ou obsidian) → carregar → detonar |
| DTap | alvo no ar: obsidian no chão sob ele → End Crystal → bater no cristal → 2º golpe de espada |
| Melee | espada com cooldown e alcance (também após o alvo gastar um totem) |

Modo "Auto" decide por: altura/tempo no ar do alvo, itens na hotbar, dano estimado no alvo e em mim (fórmula vanilla
de explosão com exposição por raycast, dificuldade e armadura), totens e pearls em voo. Anchor não é usado no Nether.
**Itens precisam estar na hotbar** (exceto totens, que o bot repõe do inventário para a mão secundária).

### Módulos (`dev.nyan.bot`)
`SimulationState` (dados centrais) · `TargetManager` · `PositionAnalyzer` · `CombatState` · `AnchorAnalyzer` ·
`CrystalAnalyzer` · `PearlAnalyzer` · `TotemManager` · `CameraController` · `MovementController` · `SkillTier` (perfis HT1–HT5) · `CpvpBot` (coordenador).

Ordem por END_CLIENT_TICK: alvo → posição → totens → cristais/anchors/pearls → combate → movimento desejado → câmera.
Câmera: decidida no tick, interpolada por frame (`WorldRenderEvents.START`). Movimento: aplicado em `KeyboardInput.tick`
(mixin) usando o yaw atual, sem pular nem agachar; strafe lateral alternado e preferência por ficar abaixo do alvo.
Totem ativado: mixin em `ClientPlayNetworkHandler.onEntityStatus` (status 35).

### Configuração (aba Bots)
Tudo do CPvP Bot fica na aba **Bots**: ativação, Skill Tier e as configurações de combate em três páginas
(a aba **Combat** ficou só com os módulos tradicionais do cliente). Os valores são os mesmos de antes e continuam
salvos com as mesmas chaves, então perfis antigos mantêm suas configurações. Tempos em ms onde indicado.
- **CPvP Tempos (ms)**: reação, colocar, carregar, detonar, trocar item, intervalo de ataque, cristal→bater, 2º golpe do DTap, timeout.
- **CPvP Câmera/Mov.**: suavização (ms), velocidade máx. (°/s), tolerância de mira, rampa de movimento, strafe, alvo perdido, novo alvo, repor totem.
- **CPvP Estratégia**: modo (Auto/Anchor/Safe Anchor/DTap), dano máx. em mim, dano mín. no alvo, tempo no ar, janela pós-totem,
  totens estimados do alvo, distância preferida, alcance do alvo, pausar com pearl.

### Skill Tiers (HT1 = melhor, HT5 = pior; padrão HT3)
Os valores das três páginas são a **base**; o tier multiplica ou limita essa base (`dev.nyan.bot.SkillTier`).
Todo atraso tem variação natural (distribuição triangular, "forma" que oscila devagar e hesitações ocasionais),
e a mira tem um desvio lento. Nenhum tier é perfeito; HT1 só erra bem menos. As checagens finais de segurança
(dano em mim antes de detonar/quebrar) são sempre exatas, em qualquer tier.

| | HT1 Especialista | HT2 Avançado | HT3 Intermediário | HT4 Básico | HT5 Iniciante |
|---|---|---|---|---|---|
| Tempos (reação, colocar, carregar, detonar, atacar...) | ×0.55 | ×0.78 | ×1.0 | ×1.35 | ×1.8 |
| Variação / hesitação | ±12% / 1% | ±15% / 3% | ±18% / 6% | ±25% / 12% | ±32% / 20% |
| Estratégias | Anchor, Safe Anchor, DTap, Melee | idem | idem (DTap exige mais tempo no ar) | Anchor, Safe Anchor, Melee | Anchor, Melee |
| Estimativa de dano ao decidir | erro ±3% | ±8% | ±15% | ±25% | ±35% |
| Mira: desvio / tolerância / suavização | 0.25° / ×0.7 / ×0.6 | 0.7° / ×0.85 / ×0.8 | 1.4° / ×1 / ×1 | 2.4° / ×1.35 / ×1.4 | 3.8° / ×1.8 / ×1.9 |
| Antecipação do movimento do alvo | 100% | 90% | 75% | 50% | 25% |
| Melee: cooldown mínimo / margem de alcance | 0.96 / 0.08 | 0.94 / 0.10 | 0.92 / 0.20 | 0.85 / 0.35 | 0.72 / 0.50 |
| Movimento: strafe / rampa | ×0.7 (imprevisível) / ×0.6 | ×0.85 / ×0.8 | ×1 / ×1 | ×1.3 / ×1.4 | ×1.7 (previsível) / ×1.9 |
| Posição abaixo do alvo | sempre | quase sempre | às vezes | não busca | não busca |
| Desvio de cristais/pearls | 100% | 90% | 70% | 40% | 15% |
| Totens: reposição / janela pós-totem | ×0.8 / 100% | ×0.9 / 90% | ×1.0 / 70% | ×1.3 / 40% | ×1.7 / ignora |
| Cristais: chance de notar por varredura (60 ms) | 100% | 90% | 60% | 35% | 20% |
| Pearls: chance de notar / raio de ameaça / pausa | 100% / 9 / sim | 90% / 8 / sim | 70% / 7 / sim | 40% / 5 / sim | 15% / 3 / não |

Se o modo escolhido em Estratégia não é permitido pelo tier (ex.: DTap em HT4/HT5), o bot usa Melee.
Perfis antigos sem tier (valor 0) passam a HT3.

### Limitações conhecidas
- Dano estimado ignora encantamentos de proteção e efeitos de poção.
- Sem pathfinding: o bot anda em linha local, desvia de bordas/lava e não pula; obstáculos de 1 bloco o fazem trocar de lado.
- Não lança pearls nem usa shield; apenas reconhece pearls/cristais/totens.

## Spear Mace Bot (novo)
Bot independente do CPvP Bot (pacote `dev.nyan.spearmace`, estado/alvo/câmera/movimento próprios). Fica em **Bots > Spear Mace**;
liga em Ativar Bot ou com a tecla **N** (parada de emergência). Só um dos dois bots fica ligado: ligar um desliga o outro.
Desligado por padrão. Pausa sozinho com qualquer tela aberta. **Use somente onde automação de combate é permitida.**

**Hotbar:** Mace, Wind Charge, Ender Pearl e o item de movimento ("Spear"). **Totem of Undying na mão secundária** (o escudo deixa de ser usado: a defesa só age se a mão secundária tiver escudo, o que o bot evita ao repor o totem).
Na 1.21.11 as Spears existem no jogo (wooden, stone, copper, iron, golden, diamond, netherite): os bots as reconhecem pelo id (`_spear`) ou pelo componente `piercing_weapon`, e o golpe (jab) usa o ataque perfurante do cliente. Sem Spear, o Spear Mace Bot usa o Tridente, senão uma espada. O CPvP Bot usa a Spear como arma corpo a corpo quando não há espada.

### Mecânicas
| Mecânica | O que faz |
|---|---|
| Altura | Só ataca de cima (`Mín. acima p/ atacar`). Abaixo de `Impulsionar abaixo de` repete o swap para subir até `Altura desejada`. |
| Tracking Aim | A mira segue o alvo o tempo todo (antecipação em ticks, suavização por frame). Lançamentos giram na hora e a mira volta ao alvo. |
| Mace Swap | Caindo (>1,5 blocos) sobre o alvo: Spear → Mace → ataque → volta ao item anterior. Só bate se a mira está no alcance. |
| Aproximação | Alvo além de `Aproximar a partir de`: o Wind Charge é lançado atrás dos pés e empurra para cima e para o alvo. |
| Backstab | Alvo com escudo na mão: gira pelo lado mais curto até ficar nas costas (o escudo só bloqueia quem está na frente) e só então bate com a Mace. |
| Sky Pearl | Wind Charge sobe; com o impulso a pearl sai por uma simulação balística (física do vanilla) e só é lançada se existir ponto de pouso alto perto do alvo. |
| Defesa | Escudo no ar, perto do alvo, fora de qualquer sequência, com a Mace na mão principal. |
| Recuperação | Caindo muito após errar o golpe: pearl reto para baixo, se o dano da queda superar o da pearl (5) e houver HP. |

Movimento constante: o bot nunca fica parado (strafe com troca aleatória, sprint, pulos), desvia de borda/lava e prefere ficar acima do alvo.

### Sobrevivência (Bots > Spear Mace > página "SM Sobrev.")
Camada `SmSurvival`, executada antes do `SmBrain` e com prioridade sobre ele. Prioridade interna: **cura > fome > poções**.

| Regra | Comportamento |
|---|---|
| Totem | Sempre um Totem of Undying na mão secundária. Se estourar (status 35) ou o slot ficar vazio, outro é equipado no mesmo tick (inventário primeiro, depois hotbar). Aviso quando acabam. |
| Vida baixa | `HP <= Vida baixa` (padrão 10, conta absorção) **ou totem estourado**, com ou sem totem: foge do alvo e come Golden Apple, até `HP >= Vida segura` (padrão 14). Precisa ter Golden Apple. |
| Fuga | Com o alvo a menos de `Dist. segura` (padrão 14): Spear Swap de afastamento (Wind Charge lançado entre os pés e o alvo, no máximo 2 swaps seguidos no ar), mira para longe do alvo e sprint. Sem golpe de Mace durante a fuga. Sem Wind Charge, foge a pé. |
| Comer | Cancela se o alvo chegar a menos de `Cancelar se <` (padrão 7) e foge de novo. Depois de `Tempo de fuga` (padrão 5 s) sem conseguir distância, come mesmo assim se o alvo estiver a mais de 4,5 blocos. |
| Fome | Faltando `Comer faltando` pontos (padrão 3, ou seja, fome <= 17): come carne (cozida primeiro; peixe, frango cru e carne podre ficam de fora) ou Golden Apple, com a mesma fuga antes. |
| Poções | No início de cada luta (novo alvo) bebe uma unidade de cada tipo de poção benéfica do inventário. Variantes do mesmo efeito: só a mais forte. Ignora poções com efeito ruim, sem efeito, Slow Falling (zera a queda e estraga o golpe de Mace) e Instant Health se a vida estiver quase cheia. Splash/Lingering não são usadas. |
| Queda | Se a queda estimada levaria quase toda a vida (e estouraria o totem), a pearl de recuperação passa a valer mesmo com HP abaixo de `HP mín. p/ pearl`, desde que sobrem mais de 5,5 de vida. Comer/beber é cancelado se precisar da recuperação. |

Comida e poções no inventário (fora da hotbar) são trazidas para um slot livre da hotbar (nunca Mace, Wind, Pearl ou Spear) antes de usar.
Todas as regras podem ser desligadas em `Sobrevivência` (Off).

### Limitações conhecidas
- A pearl teleporta para onde bate: o Sky Pearl só ganha altura onde há terreno/estrutura mais alta; em campo aberto a altura vem só dos Wind Charges.
- A explosão do Wind Charge só empurra a cerca de 2 blocos: no ar o swap só repete perto do chão (`Altura máx. swap ar`).
- O escudo na mão secundária perde lugar para o totem; a defesa com escudo só existe se não houver totem para repor.
- Sem pathfinding; nenhum item é pego do inventário (tudo na hotbar).

## Módulos de combate (aba Combat)
Cada módulo tem configurações próprias na GUI (Combat) e **tecla própria** (começa sem atalho): na GUI, botão "Tecla" no
painel do módulo (Esc ao escolher = limpar); também aparecem em Controles > Nyan Client. Os módulos que agem
(Trigger Bot, Aim Assist, Inventory Totem, Auto Armor) ficam quietos enquanto o CPvP Bot ou o Spear Mace Bot estiver
controlando. **Use somente onde automação de combate é permitida.**

| Módulo | O que faz | Configurações |
|---|---|---|
| Trigger Bot | Ataca quando o alvo de mira do jogo é uma entidade válida (alcance e blocos já considerados), só com o cooldown carregado. Spear usa o ataque perfurante (`Spears.attack`). | Alvos, cooldown mín. (%), atraso (ms), só com arma |
| Aim Assist | Escolhe o alvo no tick (FOV, distância, linha de visão) e gira a cada frame com suavização exponencial, limite de °/s e cedência ao mouse. Sem modo instantâneo (suavização mín. 40 ms, vel. mín. 20°/s). Mira já na hitbox: só acompanha. | Alvos, FOV (°), intensidade, distância máx., vel. máx., só ao atacar, mira vertical |
| Visual Hitbox | Contorno da `getBoundingBox()` real, interpolada entre ticks (`WorldRenderEvents.BEFORE_DEBUG_RENDER`). Só visual: nada é alterado nem enviado. | Entidades, distância, cor, espessura, margem de mira, eu (3a pessoa) |
| Inventory Totem **(BLATANT)** | Mão secundária sem totem e totem no inventário: abre o inventário, move o cursor em curva até o slot (ponto de chegada aleatório dentro do slot), troca com a offhand (botão 40) e fecha. Marcado em vermelho na GUI e nas notificações. | Abrir/mover/trocar/fechar (ms), variação (%), offhand ocupada |
| Auto Armor | Nota por peça (armadura + 0,5 x toughness + 2 x knockback resist. + proteções, ajustada pela durabilidade) e equipa a melhor de cada slot por cliques de inventário. Elytra nunca é equipada; Maldição de Vinculação é respeitada. | Intervalo (ms), quando (inventário aberto/sempre), trocar peças, durab. mín. (%) |

Arquivos: `dev.nyan.module.{TriggerBot,AimAssist,VisualHitbox,InventoryTotem,AutoArmor}Module`, `CombatTargets` (validação de alvos
compartilhada); mixins accessor `MouseAccessor` e `HandledScreenAccessor`. Reaproveitam `Geo`, `Spears`, `Loadout.screenSlot`.

### Criticals, Keep Sprint, W-Tap, S-Tap e Hit Sounds
| Módulo | O que faz | Configurações |
|---|---|---|
| Criticals **(BLATANT)** | Envia um micro-salto ao servidor antes do golpe, no chão e com o cooldown carregado. | Alvos, altura, cooldown mín. (%), pausar sprint |
| Keep Sprint | Restaura sprint e velocidade quando o golpe os interrompe, se as condições de corrida valerem. | Velocidade mantida (%), só no chão |
| W-Tap | Solta o W (só na entrada do jogo) por alguns ticks após o golpe. | Alvos, atraso, duração, chance, cooldown mín., só correndo, retomar sprint |
| S-Tap | Igual, trocando W por S. Tem prioridade sobre o W-Tap. | As mesmas do W-Tap |
| Hit Sounds | Som quando o servidor confirma o seu dano. | Som, volume, tom, alvos, só corpo a corpo |

- Criticals, Keep Sprint, W-Tap e S-Tap valem para golpes manuais e do Trigger Bot, ficam quietos com um bot controlando e
  não se aplicam ao ataque perfurante das Spears.
- W-Tap e S-Tap só agem enquanto o W está pressionado.
- Keep Sprint muda o movimento no cliente. Anti-cheats podem detectar Keep Sprint e Criticals.
- O volume do Hit Sounds também segue o volume geral/de interface do jogo.

### Combo Counter, Attack Indicator e Lunge Swap
| Módulo | O que faz | Configurações |
|---|---|---|
| Combo Counter | HUD com os acertos corpo a corpo seguidos (confirmados pelo servidor). Errar um golpe não zera; o tempo limite sim. | Expira em (s), zerar ao levar hit, zerar ao mudar alvo, mostrar zero |
| Attack Indicator | HUD com a carga do ataque e aviso de pronto. | Estilo, pronto em (%), ocultar se pronto, cor |
| Lunge Swap | Tecla do Spear Hotbar + botão esquerdo juntos: 1º dash (Spear), troca automática para a mão vazia (slot vazio da hotbar) e 2º dash (volta à Spear e ataca). Ligar/desligar é na GUI. | Slot da mão vazia (0 = Auto), trocar após o 1º dash, tempo na mão vazia, tempo máx. de confirmação (ticks) |

- Os dois HUDs podem ser movidos no HUD Editor.
- Lunge Swap: Spear e ao menos um slot vazio na hotbar. A tecla do Spear Hotbar é identificada sozinha (a tecla de hotbar configurada no jogo para o slot da Spear). Use somente onde macros são permitidas.

## Aba Render
Fullbright, No Fog, Time Changer, Player ESP, Mob ESP, Storage ESP, Name Tags, Chams, Clear Water, Item Physics.
Cada um tem ON/OFF, configurações e tecla própria (sem atalho por padrão). Tracers ficam dentro dos ESPs.
Limites: Chams não atravessa paredes em armaduras/itens; com Sodium/Iris a água transparente e as camadas
personalizadas podem não funcionar. ESP/Chams costumam ser proibidos em servidores.

## Novos módulos
Render: No Pumpkin Overlay, Low Fire, Container Preview, Hurt Cam.
HUD (antiga aba Visuals): Coordinates, Armor HUD (agora configurável), Effects HUD, Durability HUD, Item Counter, Clock.
Poções e armadura saíram de Indicators (agora "Sprint Indicator"). Posição dos HUDs: HUD Editor (tecla H).

## Aba Player
Auto Tool, Auto Eat, Auto Reconnect, Auto Drop, Anti AFK, Fast Place, Fast Use, Totem Counter, Armor Status, Potion Status.
Auto Drop começa sem nenhuma categoria marcada. Totens saíram do Item Counter. Muitos servidores proíbem
Fast Place/Use e automações; use onde for permitido.

## Chat, alertas e inventário (aba Player)
Inventory Cleaner, Cream Keys, Better Chat, Chat Translator, Chat Timestamps, Item Preview, Durability Alert,
Low Health Alert, Totem Warning, Chat Mention Highlight.
Chat Translator envia o texto das mensagens ao serviço externo MyMemory (inclusive privadas, se "All").

## Navegação, Spear e Sky Teleport (reimplementação)
- `dev.nyan.nav.Navigator`: navegação compartilhada pelo CPvP Bot e pelo Spear Mace Bot. Desvia de paredes, sobe degraus pulando, evita bordas/lava
  e, se ficar preso, recupera (pular → lateral → recuar → direção aleatória). O detector acumula ticks sem avanço horizontal (pular contra a parede não o zera). Colisões nunca são desligadas.
- `dev.nyan.nav.AttackKey`: clique único no botão Attack/Destroy (consumido pelo `doAttack` do jogo). Usado pelo Lunge Swap, pelo golpe de Spear dos bots e pelo CPvP com Spear. Use Item nunca é usado para atacar.
- Lunge Swap (manual): acorde Spear Hotbar + Attack/Destroy → 1º dash confirmado (a mão balança) → espera → mão vazia → Spear + Attack/Destroy (2º dash, conferido e repetido até o limite). Um passo por tick; falha de confirmação cancela sem trocar.
- `dev.nyan.nav.SkyTeleport`: Ender Pearl para cima, depois Wind Charge para cima. Intervalo em **SM Tempos (ms) > Sky: Wind após Pearl (ms)**; precisão de 1 tick (50 ms).

## Nova GUI (NyanScreen)
Baseada no mockup do Canva. Barra lateral: Movement, Utility, Combat, Visual, Bots / Settings, Exit. Grade de cards 3x3 (nome, descrição, toggle, seta) com busca e páginas
(roda do mouse também). A seta ou o corpo do card abre as configurações num painel ao lado do próprio card.
Mapa das abas antigas: Movement = Movement; Utility = Misc + Player; Combat = Combat; Visual = HUD + Render; Bots = CPvP Bot e Spear Mace Bot (páginas de configuração e Skill Tier no painel);
Settings = tamanho, opacidade, blur, sons, idioma, teclas, perfis, HUD Editor e restaurar.
