package com.ustb.research.state;

enum ResearchSection {
    PROJECTS("projects", "rsr_project", "project_id", "id"),
    ACHIEVEMENTS("achievements", "rsr_project_member", "cg_id", "id"),
    ARRIVALS("arrivals", "rsr_attachment", "arrival_id", "id"),
    EXPENSES("expenses", "rsr_project_close", "expense_id", "id"),
    PROCESS("processRecords", "rsr_award", "process_id", "id"),
    CLOSEOUTS("closeoutSubmissions", "rsr_project_achievement", "project_id", "projectId");

    final String payloadKey;
    final String table;
    final String idColumn;
    final String identityField;

    ResearchSection(String payloadKey, String table, String idColumn, String identityField) {
        this.payloadKey = payloadKey;
        this.table = table;
        this.idColumn = idColumn;
        this.identityField = identityField;
    }

    String rowPredicate() {
        return this == PROCESS ? "JSON_UNQUOTE(JSON_EXTRACT(meta_json, '$.id')) = ?" : idColumn + " = ?";
    }
}
