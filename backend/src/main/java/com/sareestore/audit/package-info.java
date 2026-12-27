/**
 * Audit log of admin changes (SPEC §6, audit_log).
 *
 * <p>Layout: {@code api} (controllers, DTOs), {@code domain} (entities, services, rules), {@code
 * persistence} (repositories). Other features call this one through its services only.
 */
package com.sareestore.audit;
