package com.necrozd.client.mixin;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.modules.misc.AutoReconnectModule;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin extends Screen {
 @Unique private String necrozd$reason="";
 @Unique private boolean necrozd$added;
 protected DisconnectedScreenMixin(Text title){super(title);}
 @Inject(method="<init>(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/text/Text;Lnet/minecraft/network/DisconnectionInfo;)V",at=@At("TAIL"))
 private void necrozd$captureReason(Screen parent,Text title,DisconnectionInfo info,CallbackInfo ci){necrozd$reason=info==null?"":info.reason().getString();}
 @Inject(method="init()V",at=@At("TAIL"))
 private void necrozd$init(CallbackInfo ci){
  if(!AutoReconnectModule.enabled()||PanicModule.isPanicking()||blocked()){AutoReconnectModule.cancel();return;}
  AutoReconnectModule.begin();necrozd$added=true;int y=height-52;
  ButtonWidget reconnect=ButtonWidget.builder(Text.literal("Reconnect now"),b->reconnect()).dimensions(width/2-204,y,100,20).build();addDrawableChild(reconnect);AutoReconnectModule.attachButton(reconnect);
  addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"),b->{AutoReconnectModule.cancel();var m=NecrozDLCClient.MODULES.byId("auto_reconnect");if(m!=null)m.setEnabled(false);}).dimensions(width/2+104,y,100,20).build());
 }
 @Unique private boolean blocked(){String s=necrozd$reason.toLowerCase(java.util.Locale.ROOT);return s.contains("ban")||s.contains("invalid username")||s.contains("invalid nickname")||s.contains("заблокир")||s.contains("недопустим");}
 @Unique private void reconnect(){AutoReconnectModule.cancel();MinecraftClient c=MinecraftClient.getInstance();if(c==null)return;ServerInfo info=c.getCurrentServerEntry();if(info==null||info.address==null||info.address.isBlank()){c.setScreen(new TitleScreen());return;}ConnectScreen.connect((Screen)(Object)this,c,ServerAddress.parse(info.address),info,false,null);}
}
