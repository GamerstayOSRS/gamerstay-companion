package diagnostics;
import com.google.gson.*;
import com.google.inject.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import net.runelite.api.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import com.questhelper.QuestHelperPlugin;
import com.questhelper.runeliteobjects.extendedruneliteobjects.RuneliteObjectManager;
import com.questhelper.questhelpers.QuestHelper;
import com.questhelper.questinfo.QuestHelperQuest;
import com.questhelper.questhelpers.QuestDetails;
import com.questhelper.panel.questorders.IronmanOptimalQuestGuide;
import com.questhelper.requirements.item.*;
import java.util.*;
import java.nio.file.*;
public class ExportQuestItems {
 static Map<String,Object> row(ItemRequirement r) {
  Map<String,Object> out=new LinkedHashMap<>();
  if(r==null) {out.put("kind","unknown");return out;}
  out.put("charged",r.isChargedItem());out.put("name",r.getName());out.put("quantity",r.getQuantity());out.put("consumed",r.isConsumedItem());
  out.put("type",r.getClass().getSimpleName());out.put("tooltip",r.getTooltip());out.put("wiki",r.getWikiUrl());
  out.put("condition",r.getConditionToHide()==null?null:r.getConditionToHide().getClass().getSimpleName());
  if(r instanceof ItemRequirements) {
   ItemRequirements group=(ItemRequirements)r;out.put("kind",group.getLogicType().toString());
   List<Object> children=new ArrayList<>();for(ItemRequirement child:group.getItemRequirements())children.add(row(child));out.put("children",children);
  } else {
   out.put("kind",r.isActualItem()?"ITEM":"NOTE");out.put("ids",r.getAllIds());
  }
  return out;
 }
 static List<Object> list(List<ItemRequirement> rs) {List<Object> out=new ArrayList<>();if(rs!=null)for(ItemRequirement r:rs)out.add(row(r));return out;}
 public static void main(String[] args)throws Exception {
  Client client=mock(Client.class); when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
  when(client.getRealSkillLevel(any())).thenReturn(1); when(client.getIntStack()).thenReturn(new int[1000]);
  QuestHelperPlugin helperPlugin=mock(QuestHelperPlugin.class,RETURNS_DEEP_STUBS);
  when(helperPlugin.getPlayerStateManager().getAccountType()).thenReturn(com.questhelper.domain.AccountType.IRONMAN);
  when(helperPlugin.getPlayerStateManager().getPlayerName()).thenReturn("Catalogue export");
  Injector injector=Guice.createInjector(new AbstractModule(){protected void configure(){
    bind(Client.class).toProvider(()->client);
    bind(ConfigManager.class).toProvider(()->mock(ConfigManager.class));
    bind(RuneliteObjectManager.class).toProvider(()->mock(RuneliteObjectManager.class));
    bind(EventBus.class).toProvider(EventBus::new);
    bind(Gson.class).toProvider(Gson::new);
    bind(QuestHelperPlugin.class).toProvider(()->helperPlugin);
  }});
  Map<String,Object> out=new LinkedHashMap<>(); List<Object> entries=new ArrayList<>(); List<String> errors=new ArrayList<>();
  for(QuestHelperQuest q:QuestHelperQuest.values()) {
   if(q.getQuestType()!=QuestDetails.Type.F2P && q.getQuestType()!=QuestDetails.Type.P2P && q.getQuestType()!=QuestDetails.Type.MINIQUEST)continue;
   QuestHelper h=q.getQuestHelper();h.setQuest(q);injector.injectMembers(h);h.setQuestHelperPlugin(injector.getInstance(QuestHelperPlugin.class));
   Map<String,Object> e=new LinkedHashMap<>();e.put("helperId",q.name());e.put("name",q.getName());e.put("gameId",q.getId());
   try {
    h.initializeRequirements();
    if (h instanceof com.questhelper.helpers.quests.thefremennikisles.TheFremennikIsles) {
      com.questhelper.helpers.quests.thefremennikisles.TheFremennikIsles isles = (com.questhelper.helpers.quests.thefremennikisles.TheFremennikIsles)h;
      isles.setupSteps(); isles.setupPanels();
    }
    e.put("required",list(h.getItemRequirements()));e.put("recommended",list(h.getItemRecommended()));
    if (q == QuestHelperQuest.HEROES_QUEST) {
      when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.BLACKARMGANG)).thenReturn(4);
      e.put("alternateRequired",list(h.getItemRequirements()));
      when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.BLACKARMGANG)).thenReturn(0);
    }
   }
   catch(Exception|AssertionError ex) {errors.add(q.name()+": "+ex);e.put("error",ex.toString());}
   entries.add(e);
  }
  out.put("quests",entries);out.put("errors",errors);
  List<String> order=new ArrayList<>();for(QuestHelperQuest q:IronmanOptimalQuestGuide.getQuestList())order.add(q.name());out.put("order",order);
  Files.writeString(Path.of(args[0]),new GsonBuilder().setPrettyPrinting().create().toJson(out));
  System.out.println("Entries: "+entries.size()+"; errors: "+errors.size());for(String s:errors)System.out.println(s);
 }
}
