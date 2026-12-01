int max = 2147483647;
int wrapped = max + 1;
int mask = (~12 & (20 | 3)) ^ 7;
int shifted = mask << 2;
