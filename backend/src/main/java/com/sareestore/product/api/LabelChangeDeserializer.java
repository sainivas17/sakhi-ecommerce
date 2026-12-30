package com.sareestore.product.api;

import com.sareestore.media.domain.ImageLabel;
import com.sareestore.product.domain.LabelChange;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** Tells a label of null, which removes it, from one that was left out, which keeps it. */
class LabelChangeDeserializer extends ValueDeserializer<LabelChange> {

  @Override
  public LabelChange deserialize(JsonParser parser, DeserializationContext context) {
    return new LabelChange(context.readValue(parser, ImageLabel.class));
  }

  @Override
  public LabelChange getNullValue(DeserializationContext context) {
    return new LabelChange(null);
  }

  @Override
  public Object getAbsentValue(DeserializationContext context) {
    return null;
  }
}
