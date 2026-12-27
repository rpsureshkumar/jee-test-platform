-- Chapter tests built before scoring stored their partial rules as free text, which the scorer cannot read.
-- Those three rules were always written together, so the whole list is replaced with the structured shape
-- {correct_options, chosen_correct, marks} that the scorer and the paper reader use.
update test_sections
set marking_scheme = jsonb_set(
        marking_scheme,
        '{partial}',
        '[{"correct_options": [4], "chosen_correct": 3, "marks": 3},
          {"correct_options": [3, 4], "chosen_correct": 2, "marks": 2},
          {"correct_options": [2, 3, 4], "chosen_correct": 1, "marks": 1}]'::jsonb),
    updated_at = now()
where marking_scheme -> 'partial' @> '[{"when": "only correct options chosen, 1 of 2 or more correct options"}]'::jsonb;
