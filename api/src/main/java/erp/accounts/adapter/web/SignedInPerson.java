package erp.accounts.adapter.web;

import erp.shared.application.Actor;

/** The principal of Spring Security. */
record SignedInPerson(Actor actor, boolean mustChangePassword) {}
