package tech.genna.TY3.controller;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LogoutIntegrationTest extends PasswordIntegrationTest {
    @Test void logoutRevokesOneSessionAndOtherSessionsStillWork() throws Exception {
        String owner="logout-"+UUID.randomUUID(),other="logout-"+UUID.randomUUID();
        String password="integration-password";
        try {
            for(String name:List.of(owner,other)) call("POST","/api/auth/register",null,
                    Map.of("username",name,"email",name+"@example.invalid","password",password),200);
            String first=login(owner,password,200),second=login(owner,password,200),unrelated=login(other,password,200);
            call("GET","/api/quizzes",first,null,200);
            assertTrue(call("POST","/api/auth/logout",first,null,204).body().isEmpty());
            call("GET","/api/quizzes",first,null,401);call("POST","/api/auth/logout",first,null,401);
            call("POST","/api/auth/logout",null,null,401);
            active(second,unrelated,login(owner,password,200));
        } finally {jdbc.update("DELETE FROM users WHERE username IN (?,?)",owner,other);}
    }
}
