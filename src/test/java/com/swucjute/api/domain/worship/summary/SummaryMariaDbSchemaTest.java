package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;

import com.swucjute.api.domain.worship.entity.Worship;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.internal.SchemaCreatorImpl;
import org.junit.jupiter.api.Test;

class SummaryMariaDbSchemaTest {
  @Test
  void mariaDbDdlContainsCaseSensitiveIdentifiersAndEveryNewForeignKey() {
    var registry =
        new StandardServiceRegistryBuilder()
            .applySetting("hibernate.dialect", "org.hibernate.dialect.MariaDBDialect")
            .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
            .applySetting(
                "hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
            .build();
    try {
      var metadata =
          new MetadataSources(registry)
              .addAnnotatedClass(Worship.class)
              .addAnnotatedClass(SummaryJob.class)
              .addAnnotatedClass(SummaryVersion.class)
              .addAnnotatedClass(SummaryControl.class)
              .addAnnotatedClass(YoutubeDiscovery.class)
              .addAnnotatedClass(YoutubeDiscoveryState.class)
              .buildMetadata();
      String ddl =
          String.join(
              "\n", new SchemaCreatorImpl(registry).generateCreationCommands(metadata, false));
      assertThat(ddl)
          .contains(
              "youtube_video_id varchar(50) collate utf8mb4_bin",
              "video_id varchar(11) collate utf8mb4_bin",
              "uk_worships_youtube_video_id",
              "fk_summary_job_worship",
              "fk_summary_version_worship",
              "fk_summary_version_job",
              "fk_summary_control_worship",
              "fk_summary_control_job",
              "fk_summary_control_version",
              "fk_youtube_discovery_worship",
              "active_job_id varchar(36)",
              "published_version_id varchar(36)");
    } finally {
      StandardServiceRegistryBuilder.destroy(registry);
    }
  }
}
