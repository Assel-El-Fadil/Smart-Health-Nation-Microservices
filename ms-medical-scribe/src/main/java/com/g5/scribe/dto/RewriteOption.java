package com.g5.scribe.dto;
public enum RewriteOption {
 IMPROVE_WRITING, MAKE_CONCISE, EXPAND_WORDING, FIX_TERMINOLOGY_GRAMMAR;
 public static RewriteOption from(RewriteStyle style){return switch(style){case IMPROVE->IMPROVE_WRITING;case CONCISE->MAKE_CONCISE;case DETAILED->EXPAND_WORDING;case TERMINOLOGY->FIX_TERMINOLOGY_GRAMMAR;};}
}
