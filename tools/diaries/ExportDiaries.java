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
import com.questhelper.requirements.Requirement;
import com.questhelper.requirements.player.SkillRequirement;
import com.questhelper.requirements.quest.QuestRequirement;
import java.util.*;
import java.nio.file.*;
/** Offline exporter only: Quest Helper is not a runtime dependency. */
public class ExportDiaries {
 static Map<String,Object> requirement(Requirement r) {
  Map<String,Object> row=new LinkedHashMap<>();
  row.put("type", "check"); row.put("text", r.getDisplayText());
  if(r instanceof SkillRequirement) {
   SkillRequirement s=(SkillRequirement)r;
   row.put("type", "skill");row.put("skill",s.getSkill().getName());row.put("level",s.getRequiredLevel());row.put("boostable",s.isCanBeBoosted());
  } else if(r instanceof QuestRequirement) {
   QuestRequirement q=(QuestRequirement)r;
   row.put("quest",q.getQuest().name());row.put("questName",q.getQuest().getName());row.put("gameId",q.getQuest().getId());
   if(q.getMinimumVarValue()==null && (q.getRequiredState()==QuestState.FINISHED || q.getRequiredState()==QuestState.IN_PROGRESS)) {
    row.put("type", "quest");row.put("state",q.getRequiredState().name());
   }
  }
  return row;
 }
 static Object field(Object o,String name)throws Exception {
  java.lang.reflect.Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
 }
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


  List<Object> rows=new ArrayList<>();
  for(QuestHelperQuest q:QuestHelperQuest.values()) {
   if(q.getQuestType()!=QuestDetails.Type.ACHIEVEMENT_DIARY)continue;
   QuestHelper h=q.getQuestHelper();h.setQuest(q);injector.injectMembers(h);h.setQuestHelperPlugin(injector.getInstance(QuestHelperPlugin.class));
   h.initializeRequirements();
   Map<String,Object> row=new LinkedHashMap<>();row.put("id",q.name());row.put("name",q.getName());
   row.put("varbit",((com.questhelper.questinfo.QuestVarbits)field(q,"varbit")).getId());row.put("completeValue",field(q,"completeValue"));
   List<Object> reqs=new ArrayList<>();
   if(h.getGeneralRequirements()!=null)for(Requirement r:h.getGeneralRequirements())reqs.add(requirement(r));
   row.put("requirements",reqs);
   row.put("combat",h.getCombatRequirements()==null?List.of():h.getCombatRequirements());
   List<String> rewards=new ArrayList<>();
   if(h.getItemRewards()!=null)h.getItemRewards().forEach(r->rewards.add(r.getDisplayText()));
   if(h.getUnlockRewards()!=null)h.getUnlockRewards().forEach(r->rewards.add(r.getDisplayText()));
   row.put("rewards",rewards);rows.add(row);
  }
  Map<String,Object> result=new LinkedHashMap<>();result.put("schema",1);result.put("sourceCommit","75b623a6bc14237831fddc10b44765c0910a4eb0");result.put("diaries",rows);
  Files.writeString(Path.of(args[0]),new GsonBuilder().setPrettyPrinting().create().toJson(result));
  System.out.println("Exported "+rows.size()+" diary tiers.");
 }
}
