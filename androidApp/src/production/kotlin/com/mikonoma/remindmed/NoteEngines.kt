package com.mikonoma.remindmed

import com.mikonoma.noteparser.EncryptedHttp
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.Engines
import com.mikonoma.noteparser.Http

/** What can read notes. The `fake` flavor adds one that needs no network. */
val noteEngines: List<Engine> get() = Engines.offered

val noteHttp: Http get() = EncryptedHttp()
