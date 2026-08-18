package com.redditclone.comment.config;

import com.redditclone.comment.entity.Comment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.CompoundIndexDefinition;
import org.springframework.data.mongodb.core.index.Index;
import org.bson.Document;

@Configuration
public class MongoConfig {
    private static final Logger log = LoggerFactory.getLogger(MongoConfig.class);

    @Bean
    public CommandLineRunner initMongoIndices(MongoTemplate mongoTemplate) {
        return args -> {
            try {
                log.info("Ensuring explicit compound indexes on 'comments' collection...");
                
                // 1. { postId: 1, parentId: 1, createdAt: -1 }
                Document idxPostParentCreated = new Document("postId", 1).append("parentId", 1).append("createdAt", -1);
                mongoTemplate.indexOps(Comment.class).ensureIndex(
                    new CompoundIndexDefinition(idxPostParentCreated).named("idx_post_parent_created")
                );

                // 2. { postId: 1, parentId: 1, score: -1 }
                Document idxPostParentScore = new Document("postId", 1).append("parentId", 1).append("score", -1);
                mongoTemplate.indexOps(Comment.class).ensureIndex(
                    new CompoundIndexDefinition(idxPostParentScore).named("idx_post_parent_score")
                );

                // 3. { parentId: 1, createdAt: -1 }
                Document idxParentCreated = new Document("parentId", 1).append("createdAt", -1);
                mongoTemplate.indexOps(Comment.class).ensureIndex(
                    new CompoundIndexDefinition(idxParentCreated).named("idx_parent_created")
                );

                // 4. { parentId: 1, score: -1 }
                Document idxParentScore = new Document("parentId", 1).append("score", -1);
                mongoTemplate.indexOps(Comment.class).ensureIndex(
                    new CompoundIndexDefinition(idxParentScore).named("idx_parent_score")
                );

                log.info("MongoDB compound indexes successfully initialized.");
            } catch (Exception e) {
                log.warn("Index creation warning: {}", e.getMessage());
            }
        };
    }
}
