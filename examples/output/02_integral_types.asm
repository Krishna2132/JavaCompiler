default rel
global _start

section .data
    __div_zero_msg: db "ArithmeticException: / by zero", 10
    __div_zero_len: equ $ - __div_zero_msg
    __lbl_v_b: db "b="
    __lbl_v_b_len: equ $ - __lbl_v_b
    __lbl_v_s: db "s="
    __lbl_v_s_len: equ $ - __lbl_v_s
    __lbl_v_ch: db "ch="
    __lbl_v_ch_len: equ $ - __lbl_v_ch
    __lbl_v_neg: db "neg="
    __lbl_v_neg_len: equ $ - __lbl_v_neg
    __lbl_v_big: db "big="
    __lbl_v_big_len: equ $ - __lbl_v_big
    __lbl_v_res: db "res="
    __lbl_v_res_len: equ $ - __lbl_v_res

section .bss
    __numbuf: resb 32
    v_b: resb 1
    alignb 2
    v_s: resw 1
    alignb 2
    v_ch: resw 1
    alignb 4
    v_neg: resd 1
    alignb 8
    v_big: resq 1
    alignb 4
    v_res: resd 1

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
    ; byte b
    mov ebx, 127
    mov byte [v_b], bl
    ; short s
    mov ebx, 32000
    mov word [v_s], bx
    ; char ch
    mov ebx, 65
    mov word [v_ch], bx
    ; int neg
    mov ebx, 42
    neg ebx
    mov dword [v_neg], ebx
    ; long big
    mov rbx, 0x186a0
    mov qword [v_big], rbx
    ; int res
    movsx ebx, byte [v_b]
    movzx esi, word [v_ch]
    add ebx, esi
    mov esi, 2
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
    mov dword [v_res], ebx
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_b]
    mov edx, __lbl_v_b_len
    syscall
    movsx rax, byte [v_b]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_s]
    mov edx, __lbl_v_s_len
    syscall
    movsx rax, word [v_s]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_ch]
    mov edx, __lbl_v_ch_len
    syscall
    movzx eax, word [v_ch]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_neg]
    mov edx, __lbl_v_neg_len
    syscall
    movsxd rax, dword [v_neg]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_big]
    mov edx, __lbl_v_big_len
    syscall
    mov rax, qword [v_big]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_res]
    mov edx, __lbl_v_res_len
    syscall
    movsxd rax, dword [v_res]
    call __print_i64
    mov rax, 60
    xor rdi, rdi
    syscall
