package com.hayaath.pos.order;

/** OPEN: taking orders. BILLED: bill printed, waiting for payment. PAID: closed. CANCELLED: voided. */
public enum OrderStatus { OPEN, BILLED, PAID, CANCELLED }
