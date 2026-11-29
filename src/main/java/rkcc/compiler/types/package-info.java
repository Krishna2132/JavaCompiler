/**
 * Extensible Java type descriptors and type classification contracts.
 *
 * <p><strong>Owner:</strong> Janesh (initial integral type system and semantic rules),
 * with shared descriptor contracts coordinated with Krishna.</p>
 *
 * <p>The initial integral descriptors ({@code byte}, {@code short}, {@code char},
 * {@code int}, and {@code long}) and their assignment, conversion, promotion,
 * and range rules are implemented by {@link rkcc.compiler.types.IntegerType},
 * {@link rkcc.compiler.types.TypeSystem}, {@link rkcc.compiler.types.TypeConverter},
 * {@link rkcc.compiler.types.IntegerPromotion}, and
 * {@link rkcc.compiler.types.RangeValidator}.</p>
 */
package rkcc.compiler.types;
