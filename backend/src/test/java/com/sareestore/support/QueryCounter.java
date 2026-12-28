package com.sareestore.support;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

/** Counts the SQL statements Hibernate sends, to catch N+1 queries (STANDARDS §2.5). */
public final class QueryCounter {

  /** Something that sends queries, such as a request. */
  @FunctionalInterface
  public interface Action {
    void run() throws Exception;
  }

  private final Statistics statistics;

  public QueryCounter(EntityManagerFactory entityManagerFactory) {
    this.statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  public long countDuring(Action action) throws Exception {
    statistics.setStatisticsEnabled(true);
    try {
      statistics.clear();
      action.run();
      return statistics.getPrepareStatementCount();
    } finally {
      statistics.setStatisticsEnabled(false);
    }
  }
}
