package com.astraquor.game.model

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class StateStoreManagementTest {
    /** In-memory implementation of the SharedPreferences contract, no Android runtime required. */
    private class Slot(var data:MutableMap<String,Any> = mutableMapOf()){
        private fun editor():SharedPreferences.Editor{
            val pending=data.toMutableMap()
            return Proxy.newProxyInstance(SharedPreferences.Editor::class.java.classLoader,
                arrayOf(SharedPreferences.Editor::class.java)){proxy,method,args->
                when(method.name){
                    "clear"->{pending.clear();proxy}
                    "remove"->{pending.remove(args!![0] as String);proxy}
                    "commit"->{data=pending.toMutableMap();true}
                    "apply"->{data=pending.toMutableMap();null}
                    else->if(method.name.startsWith("put")){
                        val key=args!![0] as String
                        val value=args[1]
                        if(value==null)pending.remove(key) else pending[key]=value
                        proxy
                    }else error(method.name)
                }
            } as SharedPreferences.Editor
        }
        val prefs:SharedPreferences=Proxy.newProxyInstance(SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java)){_,method,args->
            when(method.name){
                "getAll"->data.toMap()
                "contains"->data.containsKey(args!![0] as String)
                "edit"->editor()
                "getInt","getLong","getString","getBoolean","getFloat"->data[args!![0] as String]?:args[1]
                else->error(method.name)
            }
        } as SharedPreferences
    }
    private fun save(sector:String,hp:Int=100)=Slot(mutableMapOf("credits" to 5,"hp" to hp,"sector" to sector))
    @Test fun deletingOneSlotPreservesOthersAndTitleSettings(){
        val auto=save("Персей");auto.data["sound"]=false;auto.data["quality"]="Низкая"
        val previous=save("Вега");val manual=save("Орион");val before=save("Сириус")
        val store=StateStore(auto.prefs,manual.prefs,previous.prefs,before.prefs,"astraquor.v1")
        assertTrue(store.deleteSlot("auto"))
        assertFalse(store.hasSave())
        assertEquals(setOf("before","previous","manual"),store.storedSaves().map{it.id}.toSet())
        assertEquals(mapOf("sound" to false,"quality" to "Низкая"),auto.data)
        assertTrue(store.deleteSlot("manual"))
        assertFalse(store.deleteSlot("manual"))
        assertFalse(store.deleteSlot("unknown"))
        assertEquals(setOf("before","previous"),store.storedSaves().map{it.id}.toSet())
    }
    @Test fun destroyedShipSaveCanBeDeletedButNotLoaded(){
        val auto=save("Персей",0);val manual=save("Орион")
        val store=StateStore(auto.prefs,manual.prefs,Slot().prefs,Slot().prefs,"astraquor.v1")
        assertEquals(2,store.storedSaves().size)
        assertFalse(store.storedSaves().first{it.id=="auto"}.playable)
        assertFalse(store.restoreSlot("auto"))
        assertTrue(store.deleteSlot("auto"))
        assertTrue(store.restoreSlot("manual"))
        assertTrue(store.hasSave())
    }
    @Test fun newCampaignClearsAutoHistoryButPreservesManualSaveAndSettings(){
        val auto=save("Персей");auto.data["volume"]=25
        val previous=save("Вега");val manual=save("Орион");val before=save("Сириус")
        val store=StateStore(auto.prefs,manual.prefs,previous.prefs,before.prefs,"astraquor.v1")
        assertTrue(store.startNewCampaign())
        assertEquals(mapOf("volume" to 25),auto.data)
        assertEquals(listOf("manual"),store.storedSaves().map{it.id})
        assertTrue(store.restoreSlot("manual"))
        assertTrue(store.hasSave())
    }
}
