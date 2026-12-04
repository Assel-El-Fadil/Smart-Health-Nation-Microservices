package com.g4.msmdpclinique.service;

import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/** Readable string ids ({@code cons-043}) from an atomic per-collection counter. */
@Service
public class SequenceService {

    static final String COUNTERS = "counters";

    private final MongoOperations mongo;

    public SequenceService(MongoOperations mongo) {
        this.mongo = mongo;
    }

    public String nextId(String collection, String prefix) {
        Query counter = Query.query(where("_id").is(collection));
        if (!mongo.exists(counter, COUNTERS)) {
            initialise(counter, collection, prefix);
        }
        Document updated = mongo.findAndModify(counter, new Update().inc("seq", 1L),
                FindAndModifyOptions.options().returnNew(true), Document.class, COUNTERS);
        return "%s-%03d".formatted(prefix, updated.get("seq", Number.class).longValue());
    }

    /** Starts after the highest id already stored, so seeded documents are never reused. */
    private void initialise(Query counter, String collection, String prefix) {
        Pattern id = Pattern.compile(Pattern.quote(prefix) + "-(\\d{1,18})");
        long highest = 0;
        for (Document document : mongo.getCollection(collection).find().projection(new Document("_id", 1))) {
            Matcher matcher = id.matcher(String.valueOf(document.get("_id")));
            if (matcher.matches()) {
                highest = Math.max(highest, Long.parseLong(matcher.group(1)));
            }
        }
        try {
            mongo.upsert(counter, new Update().setOnInsert("seq", highest), COUNTERS);
        } catch (DuplicateKeyException alreadyCreatedByAnotherRequest) {
            // the counter exists, which is all we need
        }
    }
}
