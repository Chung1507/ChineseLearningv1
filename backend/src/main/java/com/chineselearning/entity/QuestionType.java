package com.chineselearning.entity;

public enum QuestionType {
    SINGLE_CHOICE("optionId"), MULTIPLE_CHOICE("optionIds"), TRUE_FALSE("boolean"),
    HANZI_INPUT("text"), PINYIN_INPUT("text"), FILL_IN_BLANK("map"), MATCHING("map"),
    WORD_ORDER("tokenIds"), HANDWRITING("strokes"), TRANSLATION("text");

    private final String answerField;

    QuestionType(String answerField) { this.answerField = answerField; }

    public String answerField() { return answerField; }
}
