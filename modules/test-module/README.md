# Test module

A minimal module that is only used by the integration example `examples/it-test-module`.
It is not published to Nexus.

Its domain `TestModule` has a singleton `Greeter` with a domain method `greet`.
The example app calls this method in its own GUI model, i.e., it executes the command
`testmodule.commands.Greet` of the module.
