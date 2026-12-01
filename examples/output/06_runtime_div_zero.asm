default rel
global _start

section .data
    __div_zero_msg: db "ArithmeticException: / by zero", 10
    __div_zero_len: equ $ - __div_zero_msg
    __lbl_v_numerator: db "numerator="
    __lbl_v_numerator_len: equ $ - __lbl_v_numerator
    __lbl_v_divisor: db "divisor="
    __lbl_v_divisor_len: equ $ - __lbl_v_divisor
    __lbl_v_quotient: db "quotient="
    __lbl_v_quotient_len: equ $ - __lbl_v_quotient

section .bss
    __numbuf: resb 32
    alignb 4
    v_numerator: resd 1
    alignb 4
    v_divisor: resd 1
    alignb 4
    v_quotient: resd 1

section .text
__print_i64:
    lea rsi, [__numbuf + 31]
    mov byte [rsi], 10
    xor r8d, r8d
    test rax, rax
    jns .pos
    mov r8d, 1
    neg rax
.pos:
    mov rcx, 10
.loop:
    xor edx, edx
    div rcx
    add dl, '0'
    dec rsi
    mov [rsi], dl
    test rax, rax
    jnz .loop
    test r8d, r8d
    jz .write
    dec rsi
    mov byte [rsi], '-'
.write:
    lea rdx, [__numbuf + 32]
    sub rdx, rsi
    mov eax, 1
    mov edi, 1
    syscall
    ret

__div_zero:
    mov eax, 1
    mov edi, 2
    lea rsi, [__div_zero_msg]
    mov edx, __div_zero_len
    syscall
    mov rax, 60
    mov rdi, 1
    syscall

_start:
    ; int numerator
    mov ebx, 42
    mov dword [v_numerator], ebx
    ; int divisor
    mov ebx, 0
    mov dword [v_divisor], ebx
    ; int quotient
    mov ebx, dword [v_numerator]
    mov esi, dword [v_divisor]
    test esi, esi
    jz __div_zero
    cmp ebx, -2147483648
    jne .L_div_ok_0
    cmp esi, -1
    jne .L_div_ok_0
    jmp .L_div_done_1
.L_div_ok_0:
    mov eax, ebx
    cdq
    idiv esi
    mov ebx, eax
.L_div_done_1:
    mov dword [v_quotient], ebx
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_numerator]
    mov edx, __lbl_v_numerator_len
    syscall
    movsxd rax, dword [v_numerator]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_divisor]
    mov edx, __lbl_v_divisor_len
    syscall
    movsxd rax, dword [v_divisor]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_quotient]
    mov edx, __lbl_v_quotient_len
    syscall
    movsxd rax, dword [v_quotient]
    call __print_i64
    mov rax, 60
    xor rdi, rdi
    syscall
