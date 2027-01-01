# Sends one packet over and over to a RADIUS server, from several ports, and counts what
# comes back. The load tests run it in a container whose address the server does not know.
#
# usage: perl stranger.pl <host> <port> <packet in hexadecimal> <packets a second> <seconds>
use strict;
use warnings;
use IO::Select;
use IO::Socket::INET;

my ($host, $port, $hex, $per_second, $seconds) = @ARGV;
my $packet = pack('H*', $hex);
my @sockets = map {
    IO::Socket::INET->new(PeerAddr => $host, PeerPort => $port, Proto => 'udp')
        or die "no socket to $host:$port: $!\n"
} 1 .. 16;

# a burst every hundredth of a second
my $burst = int($per_second / 100) || 1;
my ($sent, $failed) = (0, 0);
my $end = time + $seconds;
while (time < $end) {
    for (1 .. $burst) {
        if (defined $sockets[($sent + $failed) % @sockets]->send($packet)) {
            $sent++;
        } else {
            $failed++;
        }
    }
    select(undef, undef, undef, 0.01);
}

my $select = IO::Select->new(@sockets);
my $replies = 0;
while (my @ready = $select->can_read(2)) {
    for my $socket (@ready) {
        my $reply;
        $replies++ if defined $socket->recv($reply, 4096);
    }
}
print "sent=$sent failed=$failed replies=$replies\n";
