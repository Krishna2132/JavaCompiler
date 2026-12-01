default rel
global _start

section .data
    __div_zero_msg: db "ArithmeticException: / by zero", 10
    __div_zero_len: equ $ - __div_zero_msg
    __lbl_v_a: db "a="
    __lbl_v_a_len: equ $ - __lbl_v_a
    __lbl_v_b: db "b="
    __lbl_v_b_len: equ $ - __lbl_v_b
    __lbl_v_c: db "c="
    __lbl_v_c_len: equ $ - __lbl_v_c

section .bss
    __numbuf: resb 32
    alignb 4
    v_a: resd 1
    alignb 4
    v_b: resd 1
    alignb 4
    v_c: resd 1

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
    ; int a
    mov ebx, 10
    mov dword [v_a], ebx
    ; int b
    mov ebx, 20
    mov dword [v_b], ebx
    ; int c
    mov ebx, dword [v_a]
    mov esi, dword [v_b]
    add ebx, esi
    mov esi, 2
    imul ebx, esi
    mov esi, 5
    sub ebx, esi
    mov dword [v_c], ebx
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_a]
    mov edx, __lbl_v_a_len
    syscall
    movsxd rax, dword [v_a]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_b]
    mov edx, __lbl_v_b_len
    syscall
    movsxd rax, dword [v_b]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_c]
    mov edx, __lbl_v_c_len
    syscall
    movsxd rax, dword [v_c]
    call __print_i64
    mov rax, 60
    xor rdi, rdi
    syscall
