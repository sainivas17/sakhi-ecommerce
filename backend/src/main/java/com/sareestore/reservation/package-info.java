/**
 * Reservations and the availability state machine (SPEC §5.3, §5.4).
 *
 * <p>Layout: {@code api} (controllers, DTOs), {@code domain} (entities, services, rules), {@code
 * persistence} (repositories). Other features call this one through its services only.
 */
package com.sareestore.reservation;
