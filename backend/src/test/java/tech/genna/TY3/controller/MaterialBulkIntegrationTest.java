package tech.genna.TY3.controller;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MaterialBulkIntegrationTest extends PasswordIntegrationTest {
    @Test void foreignOrBusyMemberPreservesWholeSetThenSuccessDeletesAll() throws Exception {
        String name="bulk-"+UUID.randomUUID();UUID subject=UUID.randomUUID(),one=UUID.randomUUID(),two=UUID.randomUUID();
        UUID owner=null;
        try {
            var auth=call("POST","/api/auth/register",null,Map.of("username",name,"email",name+"@example.invalid","password","integration-password"),200);
            String token=json.readTree(auth.body()).path("token").asText();
            owner=jdbc.queryForObject("SELECT id FROM users WHERE username=?",UUID.class,name);
            jdbc.update("INSERT INTO subjects(id,user_id,name) VALUES (?,?,'Bulk')",subject,owner);
            for(UUID id:List.of(one,two)) jdbc.update("""
                    INSERT INTO materials(id,user_id,subject_id,title,file_id,original_filename,file_type,size_bytes,status,created_at)
                    VALUES (?,?,?,?,?,'fixture.txt','TXT',1,'STORED',CURRENT_TIMESTAMP)
                    """,id,owner,subject,id.toString(),UUID.randomUUID());
            call("POST","/api/materials/bulk-delete",null,Map.of("materialIds",List.of(one,two)),401);
            call("POST","/api/materials/bulk-delete",token,Map.of("materialIds",List.of(one,UUID.randomUUID())),404);
            assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM materials WHERE user_id=?",Integer.class,owner));
            jdbc.update("UPDATE materials SET status='EXTRACTING' WHERE id=?",two);
            call("POST","/api/materials/bulk-delete",token,Map.of("materialIds",List.of(one,two)),409);
            assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM materials WHERE user_id=?",Integer.class,owner));
            jdbc.update("UPDATE materials SET status='STORED' WHERE id=?",two);
            var result=call("POST","/api/materials/bulk-delete",token,Map.of("materialIds",List.of(one,two)),200);
            assertEquals(2,json.readTree(result.body()).path("deletedIds").size());
            assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM materials WHERE user_id=?",Integer.class,owner));
        } finally {
            if(owner!=null) {
                jdbc.update("DELETE FROM materials WHERE user_id=?",owner);
                jdbc.update("DELETE FROM material_file_cleanup WHERE user_id=?",owner);
                jdbc.update("DELETE FROM subjects WHERE user_id=?",owner);
                jdbc.update("DELETE FROM users WHERE id=?",owner);
            }
        }
    }
}
