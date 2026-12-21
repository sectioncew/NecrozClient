package com.necrozd.client.command;
import com.necrozd.client.modules.render.SearchBlockList;import net.minecraft.registry.Registries;import net.minecraft.util.Identifier;import net.minecraft.util.Formatting;
/** Local block search list command. */
public final class SearchCommand extends Command{
 public SearchCommand(){super("search","search <add|remove|list|clear|reset> [namespace:block]","Manage Storage ESP block identifiers.","Управление списком блоков Storage ESP.");}
 @Override public void execute(String[] a){if(a==null||a.length==0){CommandManager.warn("Использование: .search <add|remove|list|clear|reset> [блок]");return;}switch(a[0].toLowerCase(java.util.Locale.ROOT)){
 case "add"->{if(a.length<2){CommandManager.warn("Использование: .search add <namespace:block>");return;}Identifier id=Identifier.tryParse(a[1]);if(id==null||!Registries.BLOCK.containsId(id)){CommandManager.error("Неизвестный блок: "+a[1]);return;}CommandManager.chat(SearchBlockList.add(id.toString())?"Добавлен: "+id:"Уже в списке: "+id,Formatting.GREEN);}
 case "remove"->{if(a.length<2){CommandManager.warn("Использование: .search remove <namespace:block>");return;}CommandManager.chat(SearchBlockList.remove(a[1])?"Удалён: "+a[1]:"Не найден: "+a[1],Formatting.YELLOW);}
 case "list"->{String[] ids=SearchBlockList.snapshot();CommandManager.info("Search blocks ("+ids.length+"): "+String.join(", ",ids));}
 case "clear"->{SearchBlockList.clear();CommandManager.ok("Список поиска очищен.");}case "reset"->{SearchBlockList.reset();CommandManager.ok("Список поиска восстановлен.");}
 default->CommandManager.warn("Использование: .search <add|remove|list|clear|reset> [блок]");}}
}