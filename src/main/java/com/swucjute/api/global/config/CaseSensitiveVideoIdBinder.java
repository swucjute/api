package com.swucjute.api.global.config;

import org.hibernate.binder.AttributeBinder;
import org.hibernate.boot.spi.MetadataBuildingContext;
import org.hibernate.dialect.MariaDBDialect;
import org.hibernate.mapping.PersistentClass;
import org.hibernate.mapping.Property;

public class CaseSensitiveVideoIdBinder implements AttributeBinder<CaseSensitiveVideoId> {
  @Override
  public void bind(
      CaseSensitiveVideoId annotation,
      MetadataBuildingContext context,
      PersistentClass entity,
      Property property) {
    if (context.getMetadataCollector().getDatabase().getDialect() instanceof MariaDBDialect)
      property.getValue().getColumns().forEach(column -> column.setCollation("utf8mb4_bin"));
    // H2's VARCHAR comparisons are already case sensitive.
  }
}
