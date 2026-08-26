package com.jaconis.bankflow.auth;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AuthServiceApplication {
    public static void main(String[] args){
           Dotenv dotenv = Dotenv.configure()
                .directory(".")          
                .ignoreIfMissing()        
                .load();
                
        dotenv.entries().forEach(entry -> {
            if (System.getenv(entry.getKey()) == null) {
                System.setProperty(entry.getKey(), entry.getValue());
            }
        });
        SpringApplication.run(AuthServiceApplication.class, args);

        System.out.println("Auth Service running!");
    }

}
