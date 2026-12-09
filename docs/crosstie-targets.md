# CrossTieの差し替え点（RTM・NGTLib・MCTE・Minecraft本体）

段階1で作った一覧。CrossTie `62dc15b`（2026-12-08）のソースから、Mixinの対象クラスと差し替えているメソッド名だけを抜き出した（コードは写していない）。本MODはここに並ぶメソッドには書かない（docs/spec.md「差し替え点の選び方」5）。

- 「差し替え」の列は、方法（Inject・Redirectなど）をメソッド名の前に付けた。`?` は注釈から名前を読み取れなかったもの（配列や定数で指定）
- **@Overwrite** はメソッドの中身を丸ごと置き換えている。同じメソッドに本MODが`@Inject`しても、CrossTieが入ると効かないか衝突する
- このほかASMで `jp.ngt.ngtlib.io.ScriptUtil.doScript`（2種類）の中身を置き換えている

## KaizPatchX独自のクラス（8件）

| Mixin | 対象クラス | 差し替え |
| --- | --- | --- |
| AngelicaScriptTransformCacheMixin | `kaizpatch.compat.AngelicaCompat` | Inject:transformScript |
| McteWorldSetBlockDiffMixin | `mcte.world.MCTEWorld` | Inject:setBlock |
| ModelLoaderKtFallbackMixin | `kaizpatch.fixrtm.model.ModelLoaderKt` | Redirect:? |
| ModelPackLoadSpeedMixin | `rtm.modelpack.ModelPackLoadThread` | Redirect:loadModelFromConfig |
| ModelPackManagerScriptRedirectMixin | `rtm.modelpack.ModelPackManager` | Inject:getScript |
| RailMapCustomCacheMixin | `rtm.rail.util.RailMapCustom` | Inject:getLength Inject:getRailPos Inject:getRailHeight Inject:getRailYaw Inject:getRailPitch Inject:getRailRoll |
| RailTransitionSearchRangeMixin | `kaizpatch.rtm.rail.util.RailTransitionResolver` | **@Overwrite:forwardSearchPositions**（Kotlinのinternal名） |
| ScriptUtilInvocableCacheMixin | `ngtlib.io.ScriptUtil` | **@Overwrite:doScript** **@Overwrite:doScriptFunction** **@Overwrite:doScriptIgnoreError** |

## RTM（123件）

| Mixin | 対象クラス | 差し替え |
| --- | --- | --- |
| BasicSignalPartsRendererOptimizationMixin | `rtm.render.BasicSignalPartsRenderer` | Inject:init **@Overwrite:render** |
| BasicVehiclePartsRendererMixin | `rtm.render.BasicVehiclePartsRenderer` | Redirect:? |
| BasicVehiclePartsRendererOptimizationMixin | `rtm.render.BasicVehiclePartsRenderer` | **@Overwrite:render** **@Overwrite:renderParts** |
| BlockElectricalWiringBreakBlockMixin | `rtm.electric.BlockElectricalWiring` | **@Overwrite:breakBlock** |
| BlockLargeRailBaseBreakBlockMixin | `rtm.rail.BlockLargeRailBase` | **@Overwrite:breakBlock** |
| BlockLinePoleConnectionCacheMixin | `rtm.block.BlockLinePole` | Inject:isConnected |
| CameraCopyImageSubDataMixin | `rtm.gui.camera.Camera` | Redirect:? |
| CommonProxySoundRangeOptimizationMixin | `rtm.CommonProxy` | Inject:playSound |
| ContainerTrainControlPanelFormationSyncMixin | `rtm.gui.ContainerTrainControlPanel` | Inject:<init> Inject:setCurrentTab |
| DataEntryMixin | `rtm.modelpack.state.DataEntry` |  |
| DataMapMixin | `rtm.modelpack.state.DataMap` | Inject:set Inject:remove Inject:readFromNBT |
| ElectricalWiringDecorativeMixin | `rtm.electric.ElectricalWiringManager` | Inject:propagateSignal |
| EntityBogieChunkCacheMixin | `rtm.entity.train.EntityBogie` | Redirect:? |
| EntityBogieErrorLogNullMixin | `rtm.entity.train.EntityBogie` | Inject:errorLog |
| EntityBogiePhysicsMixin | `rtm.entity.train.EntityBogie` | Inject:playJointSound |
| EntityBogieUUIDLookupMixin | `rtm.entity.train.EntityBogie` | Inject:loadTrainFromUUID |
| EntityFloorSeatCollisionMixin | `rtm.entity.train.parts.EntityVehiclePart` | Inject:getCollisionBox Inject:getBoundingBox |
| EntityFloorSyncMixin | `rtm.entity.train.parts.EntityFloor` | Inject:onUpdate()V |
| EntityTrainBaseDataWatcherCacheMixin | `rtm.entity.train.EntityTrainBase` | Inject:getByteArray |
| EntityTrainBaseFormationSafeMixin | `rtm.entity.train.EntityTrainBase` | Inject:getFormation Inject:readFormationData |
| EntityTrainBaseMixin | `rtm.entity.train.EntityTrainBase` | Inject:updateSpeed |
| EntityTrainBaseOptimizationMixin | `rtm.entity.vehicle.EntityVehicleBase` | Inject:onUpdate |
| EntityTrainBasePhysicsMixin | `rtm.entity.train.EntityTrainBase` | Inject:updateMovement |
| EntityTrainBaseRiderPitchCompensationMixin | `rtm.entity.train.EntityTrainBase` | Inject:updateRiderPosition |
| EntityTrainBaseSpeedSyncMixin | `rtm.entity.train.EntityTrainBase` | Inject:getSpeed Inject:setSpeed_NoSync |
| EntityTrainBaseTickOptimizationMixin | `rtm.entity.train.EntityTrainBase` | Inject:getPantographMaxHeight Inject:updateBlockCollisionState |
| EntityTrainClientSmoothingMixin | `rtm.entity.train.EntityTrainBase` | Inject:? Inject:setPositionAndRotation Inject:onVehicleUpdate |
| EntityTrainDetectorThrottleMixin | `rtm.entity.EntityTrainDetector` | Inject:onUpdate |
| EntityVehicleBaseFixRiderPosMixin | `rtm.entity.vehicle.EntityVehicleBase` | Inject:fixRiderPos |
| EntityVehicleBaseModelSetGuardMixin | `rtm.entity.vehicle.EntityVehicleBase` | Inject:onModelChanged |
| EntityVehicleBasePacketSmoothingMixin | `rtm.entity.vehicle.EntityVehicleBase` | Inject:setPositionAndRotation2(DDDFFI)V Inject:updatePosAndRotationClient()V |
| EntityVehicleBaseSeatSyncMixin | `rtm.entity.vehicle.EntityVehicleBase` | Inject:updatePosAndRotationClient()V Inject:onVehicleUpdate()V |
| EntityVehicleBaseSyncInterpMixin | `rtm.entity.vehicle.EntityVehicleBase` | Inject:updatePosAndRotationClient |
| EntityVehiclePartCollisionNullMixin | `rtm.entity.train.parts.EntityVehiclePart` | Inject:getCollisionBox |
| EntityVehiclePartOptimizationMixin | `rtm.entity.train.parts.EntityVehiclePart` | Inject:setPartPos Inject:setPositionAndRotation2 Redirect:? |
| EntityVehiclePartOrderOptimizationMixin | `rtm.entity.train.parts.EntityVehiclePart` | Inject:? Inject:onUpdate |
| EntityVehiclePartUUIDLookupMixin | `rtm.entity.train.parts.EntityVehiclePart` | Inject:loadTrainFromUUID |
| FormationBoundaryMixin | `rtm.entity.train.util.Formation` | Inject:readFromNBT Inject:getTrainStream Inject:setEntry Inject:get Inject:getEntry Inject:isFrontCar Inject:reallocation Inject:trim |
| FormationManagerConcurrentMapMixin | `rtm.entity.train.util.FormationManager` | Redirect:<init> Inject:getNewFormationId |
| GuiSelectTexturePagingMixin | `rtm.gui.GuiSelectTexture` | Inject:renewButton **@Overwrite:initGui** |
| GuiTrainControlPanelFormationSyncMixin | `rtm.gui.GuiTrainControlPanel` | Inject:sendTabPacket Inject:setCurrentTab Inject:updateScreen |
| ItemWithModelNbtSyncGuardMixin | `rtm.item.ItemWithModel` | Inject:getModelState Inject:closeGui Inject:setModelState |
| MixinRenderUtil | `rtm.util.RenderUtil` | **@Overwrite:getLight** |
| MixinSoundAPIEntityTrainBase | `rtm.entity.train.EntityTrainBase` | Inject:setNotch Inject:setByteToDataWatcher Inject:setSpeed_NoSync |
| ModelObjectMixin | `rtm.render.ModelObject` | **@Overwrite:renderWithTexture** |
| ModelObjectPass1BlendMixin | `rtm.render.ModelObject` | Inject:render Redirect:? |
| ModelObjectRenderMixin | `rtm.render.ModelObject` | **@Overwrite:renderWithTexture** |
| ModelObjectShadeModelMixin | `rtm.render.ModelObject` | Redirect:? |
| ModelPackManagerReloadMixin | `rtm.modelpack.ModelPackManager` | Inject:getModelSet Inject:getModelList Inject:getModelFile Inject:getResource Inject:reload |
| NGTRenderHelperDoorFilterMixin | `ngtlib.renderer.NGTRenderHelper` | **@Overwrite:renderCustomModelEveryParts** **@Overwrite:addFace** **@Overwrite:addFaceWithMatrix** |
| PacketDataMapMixin | `rtm.network.PacketDataMap` | Inject:apply |
| PacketVehicleMovementSyncMixin | `rtm.network.PacketVehicleMovement` | Inject:onMessage |
| PartsDoorGhostFixMixin | `rtm.render.Parts` | Inject:render |
| PartsRendererActionPartsMixin | `rtm.render.PartsRenderer` | Inject:registerParts Inject:selectHits |
| PartsRendererBindTextureHookMixin | `rtm.render.PartsRenderer` | Inject:bindTexture |
| PartsRendererOptimizationMixin | `rtm.render.PartsRenderer` | Inject:<init> Redirect:? **@Overwrite:renderLightEffectS** |
| PartsRendererPickPassGuardMixin | `rtm.render.PartsRenderer` | Inject:render |
| PartsRendererShadeModelMixin | `rtm.render.PartsRenderer` | Redirect:? |
| PartsShadeModelMixin | `rtm.render.Parts` | Redirect:? |
| PointRSCacheMixin | `rtm.rail.util.Point` | Inject:onUpdate Redirect:? |
| RTMEventHandlerMixin | `rtm.event.RTMEventHandler` | Inject:connectedToServer Inject:onUnloadWorld Inject:onLoadWorld Inject:onPlayerLoggedIn |
| RailMapChunkLoadMixin | `rtm.rail.util.RailMap,rtm.rail.util.RailMapSlope` | Inject:? Inject:setRail Inject:breakRail |
| RailMapCreateListOptimizationMixin | `rtm.rail.util.RailMap` | **@Overwrite:createRailList** |
| RailPartsRendererMixin | `rtm.render.RailPartsRenderer` | Inject:getBrightness Inject:areRailBrightnessPositionsLoaded **@Overwrite:createMatrix** **@Overwrite:getRailBrightness** **@Overwrite:isSwitchRail** **@Overwrite:createModelRenderKey** |
| RailPartsRendererOptimizationMixin | `RailPartsRenderer` | **@Overwrite:getRailBrightness** |
| RailPartsRendererScriptGuardMixin | `rtm.render.RailPartsRenderer` | Inject:renderStaticPartsGeometry Inject:compileStaticRailParts Inject:renderRailDynamic |
| RailPropertyAutoSplitLegacyMixin | `rtm.rail.util.RailProperty` | Inject:readAutoSplit |
| RailRenderSamplingMixin | `rtm.render.RailRenderSampling` | Inject:createRailRenderSamplePlan |
| RailTessellateOptimizationMixin | `rtm.render.RailPartsRenderer` | **@Overwrite:tessellateParts** |
| RenderBlockLargeRailCacheMixin | `rtm.rail.RenderBlockLargeRail` | Redirect:? |
| RenderElectricalWiringOptimizationMixin | `rtm.electric.RenderElectricalWiring` | Inject:renderElectricalWiring Inject:getConnectedTarget Redirect:? Inject:renderConnector Inject:renderWire **@Overwrite:renderAllWire** |
| RenderEntityInstalledObjectCullingMixin | `rtm.entity.RenderEntityInstalledObject` | Inject:doRender |
| RenderEntityInstalledObjectDummySkipMixin | `rtm.entity.RenderEntityInstalledObject` | Inject:doRender |
| RenderFlagOptimizationMixin | `rtm.block.tileentity.RenderFlag` | **@Overwrite:renderFlag** |
| RenderItemWithModelCacheMixin | `rtm.item.RenderItemWithModel` | **@Overwrite:getResourceLocation** |
| RenderLargeRailOptimizationMixin | `rtm.rail.RenderLargeRail` | Inject:renderTileEntityAt |
| RenderMachineCullingMixin | `rtm.block.tileentity.RenderMachine` | Inject:renderTileEntityAt |
| RenderMarkerBlockBaseMixin | `rtm.rail.RenderMarkerBlockBase` | Redirect:? |
| RenderPaintOptimizationMixin | `rtm.block.tileentity.RenderPaint` | **@Overwrite:renderPaintAt** |
| RenderVehicleBaseContextMixin | `rtm.entity.vehicle.RenderVehicleBase` | Inject:doRender |
| RenderVehicleBaseOptimizationMixin | `rtm.entity.vehicle.RenderVehicleBase` | Redirect:? **@Overwrite:renderRollsign** |
| RtmPartsMatrixPushMixin | `rtm.render.Parts` | Redirect:? Inject:render |
| SoundUpdaterVehicleOptimizationMixin | `rtm.sound.SoundUpdaterVehicle` | Inject:update |
| SwitchTypeOptimizationMixin | `rtm.rail.util.SwitchType` | **@Overwrite:onUpdate** |
| TextureManagerReloadMixin | `rtm.modelpack.texture.TextureManager` | Inject:getProperty Inject:getTextureList |
| TileEntityCrossingGateNoCullingMixin | `rtm.block.tileentity.TileEntityMachineBase` | Inject:? Inject:getRenderBoundingBox Inject:getMaxRenderDistanceSquared **@Overwrite:injectGetRenderBoundingBox** |
| TileEntityEWBroadcastOptimizationMixin | `rtm.electric.TileEntityElectricalWiring` | Redirect:? |
| TileEntityEWConnectionMixin | `rtm.electric.TileEntityElectricalWiring` | Inject:setConnectionTo |
| TileEntityEWDisplayListCleanupMixin | `rtm.electric.TileEntityElectricalWiring` | Inject:readFromNBT Inject:invalidate Inject:onChunkUnload |
| TileEntityEWThrottleMixin | `rtm.electric.TileEntityElectricalWiring` | Inject:updateEntity |
| TileEntityEWUpdateOptimizationMixin | `rtm.electric.TileEntityElectricalWiring` | Inject:updateEntity |
| TileEntityElectricalWiringInvalidateMixin | `rtm.electric.TileEntityElectricalWiring` | Inject:onChunkUnload Redirect:? |
| TileEntityFlagAabbMixin | `rtm.block.tileentity.TileEntityFlag` | Inject:setTexture Inject:readFromNBT **@Overwrite:getRenderBoundingBox** |
| TileEntityInsulatorOptimizationMixin | `rtm.electric.TileEntityInsulator` | Inject:updateEntity |
| TileEntityLargeRailBaseOptimizationMixin | `rtm.rail.TileEntityLargeRailBase` | Inject:setStartPoint Inject:onDataPacket **@Overwrite:getBlockHeights** |
| TileEntityLargeRailCoreInvalidateMixin | `rtm.rail.TileEntityLargeRailCore` | Inject:invalidate |
| TileEntityLargeRailCoreOptimizationMixin | `rtm.rail.TileEntityLargeRailCore` | **@Overwrite:isLoaded** |
| TileEntityLargeRailCoreSwitchDisplayListMixin | `rtm.rail.TileEntityLargeRailCore` | Inject:deleteGLList Inject:invalidate Inject:onDataPacket |
| TileEntityMachineBaseAabbMixin | `rtm.block.tileentity.TileEntityMachineBase` | Inject:? Inject:setModelName Inject:readFromNBT Inject:getRenderBoundingBox |
| TileEntityMachineUpdateOptimizationMixin | `rtm.block.tileentity.TileEntityMachineBase` | Inject:setModelName Inject:readFromNBT Inject:updateEntity |
| TileEntityMarkerBroadcastOptimizationMixin | `rtm.rail.TileEntityMarker` | Redirect:? |
| TileEntityModelNameMutationDiagnosticMixin | `rtm.block.tileentity.TileEntityMachineBase,rtm.electric.TileEntitySignal` | Inject:setModelName |
| TileEntityMovingMachineOptimizationMixin | `rtm.block.tileentity.TileEntityMovingMachine` | **@Overwrite:searchMM** **@Overwrite:moveEntities** |
| TileEntityOrnamentAabbMixin | `rtm.block.tileentity.TileEntityOrnament` | Inject:setModelName Inject:setModelNameNoSync Inject:readFromNBT **@Overwrite:getRenderBoundingBox** |
| TileEntityOrnamentOptimizationMixin | `rtm.block.tileentity.TileEntityOrnament` |  |
| TileEntityPaintDisplayListMixin | `rtm.block.tileentity.TileEntityPaint` | Inject:readFromNBT Inject:setColor(IIIII)V Inject:clearColor(III)V |
| TileEntityPaintOptimizationMixin | `rtm.block.tileentity.TileEntityPaint` |  |
| TileEntityPoleOptimizationMixin | `rtm.block.tileentity.TileEntityPole` |  |
| TileEntityRailPropertyMutationDiagnosticMixin | `rtm.rail.TileEntityLargeRailCore` | Inject:readRailProperties |
| TileEntitySCWirelessOptimizationMixin | `rtm.electric.TileEntitySignalConverter.TileEntitySC_Wireless` | Inject:invalidate Inject:validate Inject:setSignalLevel(II)V Inject:updateEntity |
| TileEntitySignBoardOptimizationMixin | `rtm.block.tileentity.TileEntitySignBoard` | Inject:updateEntity |
| TileEntitySignalConverterOptimizationMixin | `rtm.electric.TileEntitySignalConverter` |  |
| TileEntitySignalNoCullingMixin | `rtm.electric.TileEntitySignal` | Inject:getRenderBoundingBox Inject:getMaxRenderDistanceSquared |
| TileEntitySignalUpdateOptimizationMixin | `rtm.electric.TileEntitySignal` | Inject:setModelName Inject:readFromNBT Inject:updateEntity |
| TileEntityUnreadSaveDiagnosticMixin | `ngtlib.block.TileEntityPlaceable,rtm.rail.TileEntityLargeRailCore` | Inject:<init> Inject:readFromNBT Inject:writeToNBT |
| TrainMinimalChunkLoaderMixin | `rtm.entity.train.EntityTrainBase` | Inject:onVehicleUpdate Inject:setDead Inject:onChunkUnload |
| TrainSoundPreloadMixin | `rtm.entity.train.EntityTrainBase` | Inject:onVehicleUpdate Inject:setModelName Inject:setByteToDataWatcher |
| TrainStandingMixin | `rtm.entity.train.EntityTrainBase` | Inject:? |
| VehicleTrackerEntryMixin | `rtm.entity.vehicle.VehicleTrackerEntry` | Redirect:? |
| VehicleTrackerSyncPhaseMixin | `rtm.entity.vehicle.VehicleTrackerEntry` | Inject:sendLocationToAllClients |
| VehicleTrackerThrottleMixin | `rtm.entity.vehicle.VehicleTrackerEntry` | Inject:<init> Redirect:? Inject:sendLocationToAllClients |
| WireManagerMixin | `rtm.electric.WireManager` | Inject:addWire Inject:removeWire Inject:clear **@Overwrite:getWireY** |
| WirePartsRendererLightingMixin | `rtm.render.WirePartsRenderer` | Inject:renderWireStatic Inject:renderWireDynamic **@Overwrite:renderWireStraight** **@Overwrite:renderWireDeflection** |

## NGTLib（一部RTM）（19件）

| Mixin | 対象クラス | 差し替え |
| --- | --- | --- |
| ActionPartsLoadNameMixin | `rtm.render.ActionParts` | Inject:render Redirect:? |
| BezierCurveOptimizationMixin | `ngtlib.math.BezierCurve` | **@Overwrite:getNearlestPoint** |
| GLHelperCleanupMixin | `ngtlib.renderer.GLHelper` | **@Overwrite:clearGLList** **@Overwrite:initGLList** **@Overwrite:deleteGLList** **@Overwrite:generateGLList** **@Overwrite:isCompiling** **@Overwrite:incrementCompileDepth** **@Overwrite:decrementCompileDepth** |
| GLHelperMousePickingFixMixin | `rtm.gui.InternalGUI` | Inject:? |
| GLHelperNestedCompileGuardMixin | `ngtlib.renderer.GLHelper` | Inject:startCompile |
| GLHelperSelectBypassMixin | `ngtlib.renderer.GLHelper` | **@Overwrite:startMousePicking** **@Overwrite:finishMousePicking** |
| InternalButtonAccessor | `rtm.gui.InternalButton` |  |
| InternalGUIMathPickingMixin | `rtm.gui.InternalGUI` | **@Overwrite:render** |
| NGTClientProxyDistanceMixin | `ngtlib.ClientProxy` | Inject:getChunkLoadDistance |
| NGTMathOptimizationMixin | `ngtlib.math.NGTMath` | **@Overwrite:pow** **@Overwrite:compare** |
| NGTRendererOptimizationMixin | `ngtlib.renderer.NGTRenderer` | Inject:renderNGTObject Redirect:? **@Overwrite:renderTileEntities** **@Overwrite:renderEntities** |
| NGTTessellatorDrawVertexArrayFixMixin | `ngtlib.renderer.NGTTessellator` | Redirect:drawVertexArray()I Inject:? |
| NGTTessellatorSelectModeFixMixin | `ngtlib.renderer.NGTTessellator` | Inject:draw |
| PacketNBTPlayerItemGuardMixin | `ngtlib.network.PacketNBT` | Inject:<init> Inject:onGetPacket |
| PacketNBTRangeBroadcastMixin | `ngtlib.network.PacketNBT` | Inject:sendToClient |
| RenderMarkerBlock1122LoadNameMixin | `rtm.rail.RenderMarkerBlock1122` | Redirect:? |
| RenderMarkerBlock1122MathPickingMixin | `rtm.rail.RenderMarkerBlock1122` | Inject:renderAnchorLine Redirect:? Inject:renderLine |
| TextureSetMixin | `ngtlib.renderer.model.TextureSet` | Redirect:? |
| TileEntityPlaceableAabbMixin | `ngtlib.block.TileEntityPlaceable` | Inject:readFromNBT Inject:setOffset(FFFZ)V Inject:setRotationRoll(FZ)V Inject:setRotationPitch(FZ)V Inject:setRotationYaw(FZ)V Inject:setScale(FZ)V |

## MCTE（11件）

| Mixin | 対象クラス | 差し替え |
| --- | --- | --- |
| EditorSafeQueueMixin | `mcte.editor.Editor` | Inject:setBlock(IIILjp/ngt/ngtlib/block/BlockSet;)V Redirect:? Inject:undo |
| ItemPainterSafeQueueMixin | `mcte.item.ItemPainter` | Redirect:? |
| MCTEKeyHandlerClientUndoMixin | `mcte.MCTEKeyHandlerClient` | Inject:keyDown |
| MCTEKeyHandlerServerUndoMixin | `mcte.MCTEKeyHandlerServer` | Inject:onKeyDown |
| PacketEditorSafeThreadMixin | `mcte.network.PacketEditor` | Inject:onMessage |
| PacketFilterSafeThreadMixin | `mcte.network.PacketFilter` | Inject:onMessage |
| PacketGeneratorSafeThreadMixin | `mcte.network.PacketGenerator` | Inject:onMessage Redirect:? |
| PacketMCTEKeySafeThreadMixin | `mcte.network.PacketMCTEKey` | Inject:onMessage |
| RenderEditorGlStateFixMixin | `mcte.editor.RenderEditor` | Inject:renderEditor Redirect:? Inject:renderBox |
| RenderMiniatureOptimizationMixin | `mcte.block.RenderMiniature` | **@Overwrite:renderMiniatureAt** **@Overwrite:renderBlocks** |
| TileEntityMiniatureOptimizationMixin | `mcte.block.TileEntityMiniature` | Inject:readFromNBT Inject:setBlockState Inject:setRotation(FZ)V Inject:invalidate Inject:onChunkUnload Inject:shouldRenderInPass Inject:getRenderBoundingBox |

## Minecraft本体（8件）

| Mixin | 対象クラス | 差し替え |
| --- | --- | --- |
| ChatComponentStyleNullGuardMixin | `net.minecraft.util.ChatComponentStyle` | Inject:equals |
| ChatComponentTextNullGuardMixin | `net.minecraft.util.ChatComponentText` | Inject:equals |
| EntityRendererRainOcclusionMixin | `net.minecraft.client.renderer.EntityRenderer` | Inject:renderRainSnow Inject:addRainParticles Redirect:? |
| ServerConfigurationManagerLoginMixin | `net.minecraft.server.management.ServerConfigurationManager` | Inject:allowUserToConnect |
| TileEntityRendererRtmLightingMixin | `net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher` | Redirect:? |
| TrainEntityInteractionRangeMixin | `net.minecraft.network.NetHandlerPlayServer` | Redirect:? |
| WorldPrecipitationHeightOcclusionMixin | `net.minecraft.world.World` | Inject:getPrecipitationHeight |
| WorldVehicleIndexMixin | `net.minecraft.world.World` | Inject:onEntityAdded Inject:onEntityRemoved |

