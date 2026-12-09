# Migração 1.21.1 -> 1.21.11 (Fabric, Yarn)

Build: Loom 1.14, Gradle 9.2.1, Loader 0.18.4, Fabric API 0.141.3+1.21.11, Yarn 1.21.11+build.4 (confirme o build mais recente do Yarn).

## Mudanças de API
- Entity: getPos -> getEntityPos; prevYaw/prevPitch -> lastYaw/lastPitch
- PlayerInventory.selectedSlot -> get/setSelectedSlot
- SwordItem removido -> ItemTags.SWORDS (via Spears.isSword)
- EntityAttributes.GENERIC_ARMOR(_TOUGHNESS) -> ARMOR(_TOUGHNESS)
- getArmorStack/getArmorItems -> getEquippedStack(EquipmentSlot)
- ItemCooldownManager.isCoolingDown(Item) -> (ItemStack)
- DrawContext: matrizes Matrix3x2fStack (pushMatrix/popMatrix, translate/scale 2D); drawBorder -> drawStrokedRectangle
- Screen: mouseClicked/Dragged/Released recebem Click; keyPressed recebe KeyInput; coordenadas via Mouses
- PositionedSoundInstance.master -> ui
- KeyBinding: novo construtor (nome, tecla, Category); Category criada em NyanClient + lang
- Input: agora PlayerInput + movementVector (escrita via InputAccessor/BotInput)
- GameRenderer.getFov retorna float
- WorldRenderEvents.START -> START_MAIN (pacote .world)
- respawn_anchor_works virou atributo de ambiente: AnchorAnalyzer usa "dimensão != Nether"

## Spears
Nova classe dev.nyan.bot.Spears: reconhecimento, ataque perfurante (attackWithPiercingWeapon) e uso como arma corpo a corpo.

## Lunge Swap
O antigo módulo Spear Swap (pular + atacar + trocar de item) foi removido e substituído por LungeSwapModule (id "lungeswap"; configurações antigas "spearswap.*" são ignoradas). O gancho de pulo (AttackHooks.applyJump / KeyboardInputMixin) foi retirado. O "Spear Swap" do Spear Mace Bot é o ciclo próprio do bot e não mudou.
